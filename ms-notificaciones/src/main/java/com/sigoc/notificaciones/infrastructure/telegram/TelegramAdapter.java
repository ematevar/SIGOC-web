package com.sigoc.notificaciones.infrastructure.telegram;

import com.sigoc.notificaciones.application.port.MensajeriaPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.beans.factory.annotation.Autowired;
import jakarta.annotation.PreDestroy;
import java.net.http.HttpClient;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Telegram Bot API. El token forma parte de la URL, así que NUNCA se registra la excepción
 * ni su mensaje: solo el tipo de fallo y el código HTTP.
 */
@Component
public class TelegramAdapter implements MensajeriaPort {

    private static final Logger LOG = LoggerFactory.getLogger(TelegramAdapter.class);
    private static final Pattern FORMATO = Pattern.compile("[A-Za-z0-9:_-]+");

    private final String token;
    private final RestClient http;
    private final RestClient polling;
    private final HttpClient transporte;
    private final int esperaSegundos;
    private volatile String bot;

    @Autowired
    public TelegramAdapter(@Value("${notificaciones.telegram.token:}") String token,
                           @Value("${notificaciones.telegram.base-url:https://api.telegram.org}") String baseUrl,
                           @Value("${notificaciones.telegram.espera-segundos:25}") int esperaSegundos) {
        this(token, baseUrl, esperaSegundos, Duration.ofSeconds(10));
    }

    public TelegramAdapter(String token, String baseUrl, int esperaSegundos, Duration tiempoEnvio) {
        if (tiempoEnvio.isZero() || tiempoEnvio.isNegative() || tiempoEnvio.compareTo(Duration.ofSeconds(10)) > 0) {
            throw new IllegalArgumentException("El plazo de envío debe estar entre 0 y 10 segundos");
        }
        this.token = token == null ? "" : token.trim();
        if (!this.token.isEmpty() && !FORMATO.matcher(this.token).matches()) {
            throw new IllegalArgumentException("TELEGRAM_BOT_TOKEN tiene un formato no válido.");
        }
        this.esperaSegundos = Math.max(0, Math.min(25, esperaSegundos));
        this.transporte = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
        this.http = cliente(baseUrl, tiempoEnvio);
        this.polling = cliente(baseUrl, Duration.ofSeconds(this.esperaSegundos + 10L));
    }

    @Override
    public boolean configurada() {
        return !token.isEmpty();
    }

    @Override
    public String nombreBot() {
        if (bot == null) {
            if (!(llamar("getMe", Map.of()).get("result") instanceof Map<?, ?> yo)
                    || !(yo.get("username") instanceof String nombre) || !nombre.matches("[A-Za-z0-9_]{3,64}")) {
                throw new TelegramNoDisponibleException();
            }
            bot = nombre;
        }
        return bot;
    }

    @Override
    public List<Actualizacion> recibir(long desde) {
        Map<?, ?> respuesta = llamar("getUpdates", Map.of(
                "offset", desde, "timeout", esperaSegundos, "allowed_updates", List.of("message")));
        List<Actualizacion> actualizaciones = new ArrayList<>();
        if (respuesta.get("result") instanceof List<?> lista) {
            for (Object elemento : lista) {
                if (!(elemento instanceof Map<?, ?> u) || !(u.get("update_id") instanceof Number id)) continue;
                long chat = 0;
                boolean privado = false;
                String texto = null;
                if (u.get("message") instanceof Map<?, ?> mensaje && mensaje.get("chat") instanceof Map<?, ?> c
                        && c.get("id") instanceof Number numero) {
                    chat = numero.longValue();
                    privado = "private".equals(c.get("type"));
                    texto = mensaje.get("text") instanceof String t ? t : null;
                }
                actualizaciones.add(new Actualizacion(id.longValue(), chat, privado, texto));
            }
        }
        return actualizaciones;
    }

    @Override
    public Resultado enviar(long chatId, String texto) {
        try {
            // Texto plano (sin parse_mode): nombres de obras o materiales no pueden inyectar formato ni enlaces ocultos.
            Map<?, ?> respuesta = publicar("sendMessage", Map.of("chat_id", chatId, "text", texto, "disable_web_page_preview", true));
            if (respuesta == null || !Boolean.TRUE.equals(respuesta.get("ok"))
                    || !(respuesta.get("result") instanceof Map<?, ?> resultado)
                    || !(resultado.get("message_id") instanceof Number id) || id.longValue() <= 0) {
                LOG.warn("Telegram no confirmó un envío; el resultado puede ser desconocido");
                return Resultado.reintentar(Duration.ZERO);
            }
            return Resultado.ENVIADO;
        } catch (RestClientResponseException e) {
            int estado = e.getStatusCode().value();
            LOG.warn("Telegram rechazó un envío: HTTP {}", estado);
            if (estado == 403) {
                return Resultado.BLOQUEADO;
            }
            return Resultado.reintentar(estado == 429 ? Duration.ofMinutes(1) : Duration.ZERO);
        } catch (RestClientException e) {
            LOG.warn("Sin respuesta de Telegram: {}", e.getClass().getSimpleName());
            return Resultado.reintentar(Duration.ZERO);
        }
    }

    private Map<?, ?> llamar(String metodo, Map<String, Object> cuerpo) {
        if (!configurada()) {
            throw new TelegramNoDisponibleException();
        }
        try {
            Map<?, ?> respuesta = publicar(metodo, cuerpo);
            if (respuesta == null || !Boolean.TRUE.equals(respuesta.get("ok"))) {
                throw new TelegramNoDisponibleException();
            }
            return respuesta;
        } catch (RestClientResponseException e) {
            LOG.warn("Telegram {} devolvió HTTP {}", metodo, e.getStatusCode().value());
            throw new TelegramNoDisponibleException();
        } catch (RestClientException e) {
            LOG.warn("Telegram {} sin respuesta: {}", metodo, e.getClass().getSimpleName());
            throw new TelegramNoDisponibleException();
        }
    }

    private RestClient cliente(String baseUrl, Duration plazo) {
        var tiempos = new JdkClientHttpRequestFactory(transporte);
        tiempos.setReadTimeout(plazo);
        return RestClient.builder().baseUrl(baseUrl).requestFactory(tiempos).build();
    }

    @PreDestroy
    public void cerrar() {
        transporte.shutdownNow();
    }

    private Map<?, ?> publicar(String metodo, Map<String, Object> cuerpo) {
        return ("getUpdates".equals(metodo) ? polling : http).post().uri("/bot" + token + "/" + metodo)
                .contentType(MediaType.APPLICATION_JSON)
                .body(cuerpo)
                .retrieve()
                .body(Map.class);
    }
}
