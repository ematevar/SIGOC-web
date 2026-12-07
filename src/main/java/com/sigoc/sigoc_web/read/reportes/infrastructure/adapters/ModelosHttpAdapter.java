package com.sigoc.sigoc_web.read.reportes.infrastructure.adapters;

import com.sigoc.sigoc_web.read.reportes.domain.ports.out.ModelosAnaliticosPort;
import com.sigoc.sigoc_web.shared.kernel.OrigenInterno;
import com.sigoc.sigoc_web.shared.kernel.exceptions.ServicioNoDisponibleException;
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
import java.util.LinkedHashMap;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Cliente del contrato v1 de ms-analitica. */
@Component
public class ModelosHttpAdapter implements ModelosAnaliticosPort {

    private static final Logger LOG = LoggerFactory.getLogger(ModelosHttpAdapter.class);
    private static final String NO_DISPONIBLE = "Los reportes inteligentes no están disponibles en este momento.";

    private final RestClient http;
    private final HttpClient transporte;
    private final String clave;

    public ModelosHttpAdapter(@Value("${sigoc.analitica.url:}") String url,
                              @Value("${sigoc.analitica.clave-interna:}") String clave) {
        this.clave = clave == null ? "" : clave.trim();
        String base = url == null ? "" : url.trim();
        if (base.isEmpty() || this.clave.isEmpty()) {
            this.http = null;
            this.transporte = null;
            return;
        }
        OrigenInterno.validar(base, "MS_ANALITICA_URL");
        this.transporte = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
        var tiempos = new JdkClientHttpRequestFactory(transporte);
        tiempos.setReadTimeout(Duration.ofSeconds(30));
        this.http = RestClient.builder().baseUrl(base).requestFactory(tiempos).build();
    }

    private record Probabilidad(String id, Double probabilidad) {
    }

    private record RespuestaRiesgo(List<Probabilidad> resultados) {
    }

    private record RespuestaTendencias(List<Tendencia> resultados) {
    }

    private record AnomaliaRecibida(String id, Double puntaje, Boolean atipico, Integer variable) { }

    private record RespuestaAnomalias(Boolean suficiente, List<AnomaliaRecibida> resultados) { }

    @Override
    public Map<String, Double> riesgoAtraso(List<FactoresObra> obras, Duration tiempoMaximo) {
        var respuesta = pedir("/api/v1/riesgo-atraso", Map.of("muestras", obras), RespuestaRiesgo.class, tiempoMaximo);
        if (respuesta.resultados() == null) throw contratoInvalido();
        Set<String> solicitados = obras.stream().map(FactoresObra::id).collect(Collectors.toSet());
        Map<String, Double> resultados = new LinkedHashMap<>();
        for (Probabilidad resultado : respuesta.resultados()) {
            if (resultado == null || resultado.id() == null || !solicitados.contains(resultado.id())
                    || resultado.probabilidad() == null || !Double.isFinite(resultado.probabilidad())
                    || resultado.probabilidad() < 0 || resultado.probabilidad() > 1
                    || resultados.putIfAbsent(resultado.id(), resultado.probabilidad()) != null) {
                throw contratoInvalido();
            }
        }
        // Los IDs ausentes siguen ausentes: la aplicación los muestra como "Sin resultado".
        return resultados;
    }

    private static ServicioNoDisponibleException contratoInvalido() {
        LOG.warn("Respuesta incompatible con el contrato de ms-analitica");
        return new ServicioNoDisponibleException(NO_DISPONIBLE);
    }

    @Override
    public Anomalias anomalias(List<Muestra> muestras, Duration tiempoMaximo) {
        var respuesta = pedir("/api/v1/anomalias", Map.of("muestras", muestras), RespuestaAnomalias.class, tiempoMaximo);
        if (respuesta.suficiente() == null || respuesta.resultados() == null) throw contratoInvalido();
        if (!respuesta.suficiente()) {
            if (!respuesta.resultados().isEmpty() || muestras.size() >= 8) throw contratoInvalido();
            return new Anomalias(false, List.of());
        }
        Map<String, Muestra> solicitados = muestras.stream().collect(Collectors.toMap(Muestra::id, Function.identity()));
        Map<String, Anomalia> resultados = new LinkedHashMap<>();
        for (AnomaliaRecibida a : respuesta.resultados()) {
            Muestra muestra = a == null ? null : solicitados.get(a.id());
            if (muestra == null || a.puntaje() == null || !Double.isFinite(a.puntaje())
                    || a.puntaje() < 0 || a.puntaje() > 1 || a.atipico() == null || a.variable() == null
                    || a.variable() < 0 || a.variable() >= muestra.valores().length || resultados.containsKey(a.id())) {
                throw contratoInvalido();
            }
            resultados.put(a.id(), new Anomalia(a.id(), a.puntaje(), a.atipico(), a.variable()));
        }
        if (resultados.size() != solicitados.size()) throw contratoInvalido();
        return new Anomalias(true, List.copyOf(resultados.values()));
    }

    @Override
    public Map<String, Tendencia> tendencias(List<Muestra> series, int horizonte, Duration tiempoMaximo) {
        var respuesta = pedir("/api/v1/tendencias", Map.of("horizonte", horizonte, "series", series), RespuestaTendencias.class, tiempoMaximo);
        if (respuesta.resultados() == null) throw contratoInvalido();
        Set<String> solicitados = series.stream().map(Muestra::id).collect(Collectors.toSet());
        Map<String, Tendencia> resultados = new LinkedHashMap<>();
        for (Tendencia t : respuesta.resultados()) {
            if (t == null || !solicitados.contains(t.id()) || !Double.isFinite(t.pendiente())
                    || t.pronostico() == null || t.pronostico().length != horizonte
                    || java.util.Arrays.stream(t.pronostico()).anyMatch(v -> !Double.isFinite(v) || v < 0)
                    || resultados.putIfAbsent(t.id(), t) != null) throw contratoInvalido();
        }
        if (resultados.size() != solicitados.size()) throw contratoInvalido();
        return resultados;
    }

    @PreDestroy
    public void cerrar() {
        if (transporte != null) transporte.shutdownNow();
    }

    private <T> T pedir(String ruta, Object cuerpo, Class<T> tipo, Duration tiempoMaximo) {
        if (http == null || tiempoMaximo.isZero() || tiempoMaximo.isNegative()) {
            throw new ServicioNoDisponibleException(NO_DISPONIBLE);
        }
        try {
            var tiempos = new JdkClientHttpRequestFactory(transporte);
            tiempos.setReadTimeout(tiempoMaximo.compareTo(Duration.ofSeconds(30)) > 0 ? Duration.ofSeconds(30) : tiempoMaximo);
            T respuesta = http.mutate().requestFactory(tiempos).build().post().uri(ruta)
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
