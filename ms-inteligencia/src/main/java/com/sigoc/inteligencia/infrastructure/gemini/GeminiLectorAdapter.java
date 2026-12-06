package com.sigoc.inteligencia.infrastructure.gemini;

import com.sigoc.inteligencia.application.port.out.LectorDocumentoPort;
import com.sigoc.inteligencia.domain.exception.LectorNoDisponibleException;
import com.sigoc.inteligencia.domain.exception.LecturaFallidaException;
import com.sigoc.inteligencia.domain.model.Documento;
import com.sigoc.inteligencia.domain.model.FacturaLeida;
import com.sigoc.inteligencia.domain.model.ItemFactura;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import jakarta.annotation.PreDestroy;
import java.net.http.HttpClient;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Adaptador hacia la API de Gemini (generateContent) con salida JSON estructurada.
 * Es la única clase que conoce a Google; la llave viaja en cabecera, nunca en la URL ni en logs.
 */
public class GeminiLectorAdapter implements LectorDocumentoPort {

    private static final Logger log = LoggerFactory.getLogger(GeminiLectorAdapter.class);

    static final String INSTRUCCIONES = """
            Eres un asistente que transcribe comprobantes de pago peruanos (facturas, boletas, guías) \
            de compras de materiales de construcción.
            Reglas:
            - Copia solo lo que está impreso o escrito en el documento. No inventes ni completes datos.
            - Si un dato no se ve o no se puede leer con seguridad, devuélvelo como null.
            - rucEmisor: los 11 dígitos del RUC de quien EMITE el comprobante (no el del cliente).
            - serieNumero: con el formato SERIE-NUMERO, por ejemplo F001-000245.
            - fechaEmision: en formato AAAA-MM-DD.
            - moneda: PEN si dice soles o S/, USD si dice dólares o US$.
            - Montos como números con punto decimal, sin símbolo de moneda ni separador de miles.
            - items: una entrada por cada línea de detalle, en el mismo orden.
            - Si la imagen no es un comprobante de pago, pon esComprobante en false.
            """;

    static final Map<String, Object> ESQUEMA = Map.of(
            "type", "OBJECT",
            "properties", Map.ofEntries(
                    Map.entry("esComprobante", Map.of("type", "BOOLEAN")),
                    Map.entry("rucEmisor", texto()),
                    Map.entry("razonSocialEmisor", texto()),
                    Map.entry("tipoComprobante", Map.of("type", "STRING", "nullable", true,
                            "enum", List.of("FACTURA", "BOLETA", "GUIA", "OTRO"))),
                    Map.entry("serieNumero", texto()),
                    Map.entry("fechaEmision", texto()),
                    Map.entry("moneda", Map.of("type", "STRING", "nullable", true, "enum", List.of("PEN", "USD"))),
                    Map.entry("items", Map.of("type", "ARRAY", "items", Map.of(
                            "type", "OBJECT",
                            "properties", Map.of(
                                    "descripcion", texto(),
                                    "unidad", texto(),
                                    "cantidad", numero(),
                                    "precioUnitario", numero(),
                                    "importe", numero()),
                            "required", List.of("descripcion")))),
                    Map.entry("subtotal", numero()),
                    Map.entry("igv", numero()),
                    Map.entry("total", numero())),
            "required", List.of("esComprobante", "items"));

    private final GeminiProperties props;
    private final RestClient http;
    private final HttpClient transporte;
    private final JsonMapper json;
    private final long pausaReintentoMs;

    public GeminiLectorAdapter(GeminiProperties props, JsonMapper json) {
        this(props, json, null, 2000);
    }

    /** Para pruebas: permite simular a Gemini sin salir a internet. */
    GeminiLectorAdapter(GeminiProperties props, JsonMapper json, RestClient.Builder builder, long pausaReintentoMs) {
        this.props = props;
        this.json = json;
        this.transporte = builder == null ? HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build() : null;
        if (builder == null) {
            var tiempos = new JdkClientHttpRequestFactory(transporte);
            tiempos.setReadTimeout(Duration.ofSeconds(props.timeoutSegundos()));
            builder = RestClient.builder().requestFactory(tiempos);
        }
        this.http = builder.baseUrl(props.baseUrl()).build();
        this.pausaReintentoMs = pausaReintentoMs;
    }

    @PreDestroy
    public void cerrar() {
        if (transporte != null) transporte.shutdownNow();
    }

    @Override
    public boolean disponible() {
        return props.configurado();
    }

    @Override
    public FacturaLeida leerFactura(Documento documento) {
        GeminiDtos.Respuesta respuesta = llamar(documento);
        return aFacturaLeida(extraerJson(respuesta));
    }

    private GeminiDtos.Respuesta llamar(Documento documento) {
        Map<String, Object> cuerpo = Map.of(
                "contents", List.of(Map.of("role", "user", "parts", List.of(
                        Map.of("text", INSTRUCCIONES),
                        Map.of("inline_data", Map.of(
                                "mime_type", documento.tipo().mime(),
                                "data", Base64.getEncoder().encodeToString(documento.contenido())))))),
                "generationConfig", Map.of(
                        "temperature", 0,
                        "responseMimeType", "application/json",
                        "responseSchema", ESQUEMA));
        long inicio = System.nanoTime();
        try {
            GeminiDtos.Respuesta r = enviarConUnReintento(cuerpo);
            log.info("Gemini respondió en {} ms ({} bytes, {})",
                    (System.nanoTime() - inicio) / 1_000_000, documento.tamanio(), documento.tipo());
            return r;
        } catch (RestClientResponseException e) {
            int status = e.getStatusCode().value();
            log.warn("Gemini devolvió HTTP {}", status);
            if (status == 401 || status == 403 || (status == 400 && e.getResponseBodyAsString().contains("API key"))) {
                throw new LectorNoDisponibleException("La IA rechazó la llave configurada. Revisa GEMINI_API_KEY.");
            }
            if (status == 404) {
                throw new LectorNoDisponibleException("El modelo de IA configurado ya no existe. Revisa GEMINI_MODELO.");
            }
            if (status == 429) {
                throw new LectorNoDisponibleException("La IA alcanzó su límite de uso. Intenta de nuevo en un minuto.");
            }
            if (status >= 500) {
                throw new LectorNoDisponibleException("El servicio de IA no está disponible en este momento.");
            }
            throw new LecturaFallidaException("La IA no pudo procesar este archivo. Prueba con una foto más nítida.");
        } catch (ResourceAccessException e) {
            Throwable causa = e.getMostSpecificCause();
            log.warn("Sin respuesta de Gemini: {}", causa.getClass().getSimpleName());
            if (esErrorDeCertificado(e)) {
                throw new LectorNoDisponibleException(
                        "No se pudo establecer una conexión segura con la IA. Revisa los certificados del servidor.", e);
            }
            throw new LectorNoDisponibleException("La IA no respondió a tiempo. Intenta de nuevo o registra la compra a mano.", e);
        } catch (RestClientException e) {
            Throwable causa = e.getMostSpecificCause();
            log.warn("Respuesta de Gemini incompleta: {}", causa.getClass().getSimpleName());
            if (causa instanceof java.io.IOException) {
                throw new LectorNoDisponibleException("La IA no respondió a tiempo. Intenta de nuevo o registra la compra a mano.", e);
            }
            throw new LecturaFallidaException("La respuesta de la IA no se pudo interpretar.", e);
        }
    }

    /** Gemini a veces responde 503 por demanda alta: se reintenta una sola vez antes de rendirse. */
    private GeminiDtos.Respuesta enviarConUnReintento(Map<String, Object> cuerpo) {
        long inicio = System.nanoTime();
        try {
            return enviar(cuerpo, restante(inicio));
        } catch (RestClientResponseException e) {
            int status = e.getStatusCode().value();
            if (status != 503 && status != 500) {
                throw e;
            }
            log.info("Gemini saturado (HTTP {}); se reintenta una vez", status);
            if (restante(inicio).toMillis() <= pausaReintentoMs) {
                throw new ResourceAccessException("Presupuesto de IA agotado");
            }
            esperar(pausaReintentoMs);
            return enviar(cuerpo, restante(inicio));
        }
    }

    private Duration restante(long inicio) {
        long restante = Duration.ofSeconds(props.timeoutSegundos()).toNanos() - (System.nanoTime() - inicio);
        if (restante <= 0) throw new ResourceAccessException("Presupuesto de IA agotado");
        return Duration.ofNanos(restante);
    }

    private GeminiDtos.Respuesta enviar(Map<String, Object> cuerpo, Duration tiempoMaximo) {
        RestClient cliente = http;
        if (transporte != null) {
            var tiempos = new JdkClientHttpRequestFactory(transporte);
            tiempos.setReadTimeout(tiempoMaximo);
            cliente = http.mutate().requestFactory(tiempos).build();
        }
        return cliente.post()
                .uri("/v1beta/models/{modelo}:generateContent", props.modelo())
                .header("x-goog-api-key", props.apiKey())
                .contentType(MediaType.APPLICATION_JSON)
                .body(cuerpo)
                .retrieve()
                .body(GeminiDtos.Respuesta.class);
    }

    private static void esperar(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ResourceAccessException("Lectura de IA interrumpida");
        }
    }

    private static boolean esErrorDeCertificado(Throwable e) {
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (t instanceof javax.net.ssl.SSLException || t instanceof java.security.cert.CertificateException
                    || t instanceof java.security.GeneralSecurityException) {
                return true;
            }
        }
        return false;
    }

    GeminiDtos.FacturaIa extraerJson(GeminiDtos.Respuesta r) {
        if (r == null) {
            throw new LecturaFallidaException("La IA no devolvió respuesta.");
        }
        if (r.promptFeedback() != null && r.promptFeedback().blockReason() != null) {
            throw new LecturaFallidaException("La IA no aceptó procesar esta imagen.");
        }
        if (r.candidates() == null || r.candidates().isEmpty() || r.candidates().getFirst().content() == null
                || r.candidates().getFirst().content().parts() == null) {
            throw new LecturaFallidaException("La IA no devolvió datos del comprobante.");
        }
        StringBuilder texto = new StringBuilder();
        for (GeminiDtos.Parte p : r.candidates().getFirst().content().parts()) {
            if (p.text() != null) texto.append(p.text());
        }
        try {
            return json.readValue(texto.toString(), GeminiDtos.FacturaIa.class);
        } catch (JacksonException e) {
            throw new LecturaFallidaException("La respuesta de la IA no tiene el formato esperado.", e);
        }
    }

    static FacturaLeida aFacturaLeida(GeminiDtos.FacturaIa f) {
        if (f == null || Boolean.FALSE.equals(f.esComprobante())) {
            throw new LecturaFallidaException("La imagen no parece un comprobante de pago.");
        }
        List<ItemFactura> items = f.items() == null ? List.of() : f.items().stream()
                .map(i -> new ItemFactura(limpio(i.descripcion()), limpio(i.unidad()),
                        i.cantidad(), i.precioUnitario(), i.importe()))
                .toList();
        return new FacturaLeida(
                soloDigitos(f.rucEmisor()),
                limpio(f.razonSocialEmisor()),
                limpio(f.tipoComprobante()),
                serie(f.serieNumero()),
                fecha(f.fechaEmision()),
                moneda(f.moneda()),
                items,
                f.subtotal(),
                f.igv(),
                f.total(),
                List.of());
    }

    private static String limpio(String s) {
        if (s == null) return null;
        String t = s.strip().replaceAll("\\s+", " ");
        return t.isEmpty() ? null : t;
    }

    private static String soloDigitos(String s) {
        if (s == null) return null;
        String d = s.replaceAll("\\D", "");
        return d.isEmpty() ? null : d;
    }

    private static String serie(String s) {
        String t = limpio(s);
        return t == null ? null : t.replace(" ", "").toUpperCase(Locale.ROOT);
    }

    private static String moneda(String s) {
        String t = limpio(s);
        if (t == null) return null;
        t = t.toUpperCase(Locale.ROOT);
        if (t.equals("S/") || t.equals("SOLES")) return "PEN";
        if (t.equals("US$") || t.equals("$") || t.equals("DOLARES") || t.equals("DÓLARES")) return "USD";
        return t;
    }

    private static LocalDate fecha(String s) {
        String t = limpio(s);
        if (t == null) return null;
        try {
            return LocalDate.parse(t);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    private static Map<String, Object> texto() {
        return Map.of("type", "STRING", "nullable", true);
    }

    private static Map<String, Object> numero() {
        return Map.of("type", "NUMBER", "nullable", true);
    }
}
