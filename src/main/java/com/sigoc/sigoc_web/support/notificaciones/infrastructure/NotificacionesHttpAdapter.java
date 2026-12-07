package com.sigoc.sigoc_web.support.notificaciones.infrastructure;

import com.sigoc.sigoc_web.shared.kernel.OrigenInterno;
import com.sigoc.sigoc_web.shared.kernel.exceptions.ServicioNoDisponibleException;
import com.sigoc.sigoc_web.support.notificaciones.domain.ports.out.MensajeriaPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import jakarta.annotation.PreDestroy;
import java.net.http.HttpClient;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/** Cliente del contrato v1 de ms-notificaciones. El token de Telegram nunca vive en SIGOC. */
@Component
public class NotificacionesHttpAdapter implements MensajeriaPort {

    private static final Logger LOG = LoggerFactory.getLogger(NotificacionesHttpAdapter.class);
    private static final String NO_DISPONIBLE = "Los avisos por Telegram no están disponibles en este momento.";

    private final RestClient http;
    private final HttpClient transporte;
    private final String clave;

    public NotificacionesHttpAdapter(@Value("${sigoc.notificaciones.url:}") String url,
                                     @Value("${sigoc.notificaciones.clave-interna:}") String clave) {
        this.clave = clave == null ? "" : clave.trim();
        String base = url == null ? "" : url.trim();
        if (base.isEmpty() || this.clave.isEmpty()) {
            this.http = null;
            this.transporte = null;
            return;
        }
        OrigenInterno.validar(base, "MS_NOTIFICACIONES_URL");
        this.transporte = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
        var tiempos = new JdkClientHttpRequestFactory(transporte);
        tiempos.setReadTimeout(Duration.ofSeconds(15));
        this.http = RestClient.builder().baseUrl(base).requestFactory(tiempos).build();
    }

    private record EstadoVinculo(boolean vinculado) {
    }

    private record Encolados(int encolados) {
    }

    @PreDestroy
    public void cerrar() {
        if (transporte != null) transporte.shutdownNow();
    }

    @Override
    public boolean disponible() {
        return http != null;
    }

    @Override
    public boolean vinculado(String sujeto) {
        return llamar(() -> http.get().uri("/api/v1/vinculos/{sujeto}", sujeto)
                .header("X-Api-Key", clave).retrieve().body(EstadoVinculo.class)).vinculado();
    }

    @Override
    public Enlace crearEnlace(String sujeto) {
        Enlace enlace = llamar(() -> http.put().uri("/api/v1/vinculos/{sujeto}", sujeto)
                .header("X-Api-Key", clave).retrieve().body(Enlace.class));
        // El navegador abrirá este enlace: solo se acepta el dominio de Telegram.
        if (enlace.url() == null || !enlace.url().startsWith("https://t.me/")) {
            throw new ServicioNoDisponibleException(NO_DISPONIBLE);
        }
        return enlace;
    }

    @Override
    public void eliminarVinculo(String sujeto) {
        llamar(() -> http.delete().uri("/api/v1/vinculos/{sujeto}", sujeto)
                .header("X-Api-Key", clave).retrieve().toBodilessEntity());
    }

    @Override
    public int enviar(List<String> sujetos, String claveAviso, String texto) {
        return llamar(() -> http.post().uri("/api/v1/mensajes")
                .header("X-Api-Key", clave)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("destinatarios", sujetos, "clave", claveAviso, "texto", texto))
                .retrieve().body(Encolados.class)).encolados();
    }

    private <T> T llamar(Supplier<T> peticion) {
        if (http == null) {
            throw new ServicioNoDisponibleException(NO_DISPONIBLE);
        }
        try {
            T respuesta = peticion.get();
            if (respuesta == null) {
                throw new ServicioNoDisponibleException(NO_DISPONIBLE);
            }
            return respuesta;
        } catch (RestClientResponseException e) {
            LOG.warn("ms-notificaciones respondió HTTP {}", e.getStatusCode().value());
            throw new ServicioNoDisponibleException(NO_DISPONIBLE);
        } catch (RestClientException e) {
            LOG.warn("Sin respuesta válida de ms-notificaciones: {}", e.getClass().getSimpleName());
            throw new ServicioNoDisponibleException(NO_DISPONIBLE, e);
        }
    }
}
