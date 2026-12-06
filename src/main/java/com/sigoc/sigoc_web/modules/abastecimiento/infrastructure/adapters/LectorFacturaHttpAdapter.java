package com.sigoc.sigoc_web.modules.abastecimiento.infrastructure.adapters;

import com.sigoc.sigoc_web.modules.abastecimiento.domain.models.LecturaFactura;
import com.sigoc.sigoc_web.modules.abastecimiento.domain.ports.out.LectorFacturaPort;
import com.sigoc.sigoc_web.shared.kernel.OrigenInterno;
import com.sigoc.sigoc_web.shared.kernel.exceptions.ReglaNegocioException;
import com.sigoc.sigoc_web.shared.kernel.exceptions.ServicioNoDisponibleException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import jakarta.annotation.PreDestroy;
import java.net.http.HttpClient;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.time.Duration;

/** Cliente del contrato v1 de ms-inteligencia. La llave de Gemini nunca vive en SIGOC. */
@Component
public class LectorFacturaHttpAdapter implements LectorFacturaPort {

    private static final Logger LOG = LoggerFactory.getLogger(LectorFacturaHttpAdapter.class);
    private static final String NO_DISPONIBLE = "La lectura con IA no está disponible. Registra la compra a mano.";

    private final RestClient http;
    private final HttpClient transporte;
    private final String clave;

    public LectorFacturaHttpAdapter(@Value("${sigoc.ia.url:}") String url,
                                    @Value("${sigoc.ia.clave-interna:}") String clave,
                                    @Value("${sigoc.ia.timeout-segundos:90}") int timeoutSegundos) {
        this.clave = clave == null ? "" : clave.trim();
        String base = url == null ? "" : url.trim();
        if (base.isEmpty() || this.clave.isEmpty()) {
            this.http = null;
            this.transporte = null;
            return;
        }
        OrigenInterno.validar(base, "MS_INTELIGENCIA_URL");
        this.transporte = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        var tiempos = new JdkClientHttpRequestFactory(transporte);
        tiempos.setReadTimeout(Duration.ofSeconds(Math.max(5, Math.min(90, timeoutSegundos))));
        this.http = RestClient.builder().baseUrl(base).requestFactory(tiempos).build();
    }

    @PreDestroy
    public void cerrar() {
        if (transporte != null) transporte.shutdownNow();
    }

    @Override
    public LecturaFactura leer(byte[] documento, String tipoMime) {
        if (http == null) {
            throw new ServicioNoDisponibleException(NO_DISPONIBLE);
        }
        var cuerpo = new LinkedMultiValueMap<String, Object>();
        cuerpo.add("archivo", new ByteArrayResource(documento) {
            @Override
            public String getFilename() {
                return "comprobante." + tipoMime.substring(tipoMime.indexOf('/') + 1);
            }
        });
        try {
            LecturaFactura lectura = http.post().uri("/api/v1/facturas/lecturas")
                    .header("X-Api-Key", clave)
                    .contentType(MediaType.MULTIPART_FORM_DATA)
                    .body(cuerpo)
                    .retrieve()
                    .body(LecturaFactura.class);
            if (lectura == null) {
                throw new ServicioNoDisponibleException(NO_DISPONIBLE);
            }
            return lectura;
        } catch (RestClientResponseException ex) {
            int estado = ex.getStatusCode().value();
            LOG.warn("ms-inteligencia respondió HTTP {}", estado);
            if (estado == 400 || estado == 413) {
                throw new ReglaNegocioException("El lector no admitió el archivo. Prueba con otra foto o PDF.");
            }
            if (estado == 422) {
                throw new ReglaNegocioException("No se pudo leer el comprobante. Prueba con una foto más nítida o regístralo a mano.");
            }
            throw new ServicioNoDisponibleException(NO_DISPONIBLE);
        } catch (RestClientException ex) {
            LOG.warn("Sin respuesta válida de ms-inteligencia: {}", ex.getClass().getSimpleName());
            throw new ServicioNoDisponibleException(NO_DISPONIBLE, ex);
        }
    }
}
