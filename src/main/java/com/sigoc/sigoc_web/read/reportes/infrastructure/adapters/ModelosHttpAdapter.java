package com.sigoc.sigoc_web.read.reportes.infrastructure.adapters;

import com.sigoc.sigoc_web.read.reportes.domain.ports.out.ModelosAnaliticosPort;
import com.sigoc.sigoc_web.shared.kernel.OrigenInterno;
import com.sigoc.sigoc_web.shared.kernel.exceptions.ServicioNoDisponibleException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Cliente del contrato v1 de ms-analitica. */
@Component
public class ModelosHttpAdapter implements ModelosAnaliticosPort {

    private static final Logger LOG = LoggerFactory.getLogger(ModelosHttpAdapter.class);
    private static final String NO_DISPONIBLE = "Los reportes inteligentes no están disponibles en este momento.";

    private final RestClient http;
    private final String clave;

    public ModelosHttpAdapter(@Value("${sigoc.analitica.url:}") String url,
                              @Value("${sigoc.analitica.clave-interna:}") String clave) {
        this.clave = clave == null ? "" : clave.trim();
        String base = url == null ? "" : url.trim();
        if (base.isEmpty() || this.clave.isEmpty()) {
            this.http = null;
            return;
        }
        OrigenInterno.validar(base, "MS_ANALITICA_URL");
        var tiempos = new SimpleClientHttpRequestFactory();
        tiempos.setConnectTimeout(Duration.ofSeconds(3));
        tiempos.setReadTimeout(Duration.ofSeconds(30));
        this.http = RestClient.builder().baseUrl(base).requestFactory(tiempos).build();
    }

    private record Probabilidad(String id, double probabilidad) {
    }

    private record RespuestaRiesgo(List<Probabilidad> resultados) {
    }

    private record RespuestaTendencias(List<Tendencia> resultados) {
    }

    @Override
    public Map<String, Double> riesgoAtraso(List<FactoresObra> obras) {
        return pedir("/api/v1/riesgo-atraso", Map.of("muestras", obras), RespuestaRiesgo.class).resultados()
                .stream().collect(Collectors.toMap(Probabilidad::id, Probabilidad::probabilidad));
    }

    @Override
    public Anomalias anomalias(List<Muestra> muestras) {
        return pedir("/api/v1/anomalias", Map.of("muestras", muestras), Anomalias.class);
    }

    @Override
    public Map<String, Tendencia> tendencias(List<Muestra> series, int horizonte) {
        return pedir("/api/v1/tendencias", Map.of("horizonte", horizonte, "series", series), RespuestaTendencias.class)
                .resultados().stream().collect(Collectors.toMap(Tendencia::id, Function.identity()));
    }

    private <T> T pedir(String ruta, Object cuerpo, Class<T> tipo) {
        if (http == null) {
            throw new ServicioNoDisponibleException(NO_DISPONIBLE);
        }
        try {
            T respuesta = http.post().uri(ruta)
                    .header("X-Api-Key", clave)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(cuerpo)
                    .retrieve()
                    .body(tipo);
            if (respuesta == null) {
                throw new ServicioNoDisponibleException(NO_DISPONIBLE);
            }
            return respuesta;
        } catch (RestClientResponseException e) {
            LOG.warn("ms-analitica respondió HTTP {}", e.getStatusCode().value());
            throw new ServicioNoDisponibleException(NO_DISPONIBLE);
        } catch (RestClientException e) {
            LOG.warn("Sin respuesta válida de ms-analitica: {}", e.getClass().getSimpleName());
            throw new ServicioNoDisponibleException(NO_DISPONIBLE, e);
        }
    }
}
