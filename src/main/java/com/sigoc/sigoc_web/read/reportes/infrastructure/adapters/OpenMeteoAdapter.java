package com.sigoc.sigoc_web.read.reportes.infrastructure.adapters;

import com.sigoc.sigoc_web.read.reportes.domain.ports.out.ClimaPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import com.sigoc.sigoc_web.read.reportes.domain.ports.out.PlazoConsulta;
import jakarta.annotation.PreDestroy;
import java.net.http.HttpClient;
import java.util.concurrent.atomic.AtomicBoolean;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * API externa Open-Meteo (sin llave). La URL base es fija por configuración y lo único que
 * se envía es el nombre de una ciudad tomado de la ubicación: nunca la dirección completa.
 */
@Component
public class OpenMeteoAdapter implements ClimaPort {

    private static final Logger LOG = LoggerFactory.getLogger(OpenMeteoAdapter.class);
    private static final Duration VIGENCIA = Duration.ofHours(1);
    private static final double LLUVIA_MM = 1.0;

    private record Guardado(Instant hasta, Optional<Pronostico> valor) {
    }

    private final boolean habilitado;
    private final String geocodificacion;
    private final String pronostico;
    private final HttpClient transporte;
    private final AtomicBoolean consultando = new AtomicBoolean();
    private volatile Instant reintentarDesde = Instant.MIN;
    private static final Duration PAUSA_FALLO = Duration.ofSeconds(30);
    private final Clock reloj;
    private final Map<String, Guardado> cache = new ConcurrentHashMap<>();

    public OpenMeteoAdapter(@Value("${sigoc.clima.habilitado:true}") boolean habilitado,
                            @Value("${sigoc.clima.geocodificacion-url:https://geocoding-api.open-meteo.com}") String geocodificacion,
                            @Value("${sigoc.clima.pronostico-url:https://api.open-meteo.com}") String pronostico,
                            Clock reloj) {
        this.habilitado = habilitado;
        this.geocodificacion = geocodificacion;
        this.pronostico = pronostico;
        this.reloj = reloj;
        this.transporte = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
    }

    /** De "Av. Ejército 123, Cayma, Arequipa" prueba "Arequipa" y luego "Cayma"; omite partes con números. */
    static List<String> ciudades(String ubicacion) {
        if (ubicacion == null) {
            return List.of();
        }
        List<String> partes = new ArrayList<>();
        for (String parte : ubicacion.split("[,;/]| - ")) {
            String limpia = parte.strip();
            if (limpia.length() >= 3 && limpia.length() <= 60 && limpia.matches("[\\p{L} .'-]+")
                    && !limpia.equalsIgnoreCase("Perú") && !limpia.equalsIgnoreCase("Peru")) {
                partes.add(limpia);
            }
        }
        Collections.reverse(partes);
        return partes.stream().limit(2).toList();
    }

    @Override
    public Optional<Pronostico> lluviaProximaSemana(String ubicacion, Duration tiempoMaximo) {
        if (!habilitado || tiempoMaximo.isZero() || tiempoMaximo.isNegative()) return Optional.empty();
        PlazoConsulta plazo = new PlazoConsulta(tiempoMaximo.compareTo(Duration.ofSeconds(5)) > 0
                ? Duration.ofSeconds(5) : tiempoMaximo);
        for (String ciudad : ciudades(ubicacion)) {
            String clave = ciudad.toLowerCase(Locale.ROOT);
            Guardado guardado = cache.get(clave);
            if (guardado != null && reloj.instant().isBefore(guardado.hasta())) {
                if (guardado.valor().isPresent()) return guardado.valor();
                continue;
            }
            // Solo una consulta remota simultánea; las demás degradan sin esperar un bloqueo.
            if (plazo.restante().isZero() || reloj.instant().isBefore(reintentarDesde)
                    || !consultando.compareAndSet(false, true)) return Optional.empty();
            try {
                Optional<Pronostico> resultado = consultar(ciudad, plazo);
                reintentarDesde = Instant.MIN;
                guardar(clave, new Guardado(reloj.instant().plus(VIGENCIA), resultado));
                if (resultado.isPresent()) return resultado;
            } catch (RestClientException | RespuestaClimaInvalida e) {
                reintentarDesde = reloj.instant().plus(PAUSA_FALLO);
                guardar(clave, new Guardado(reintentarDesde, Optional.empty()));
                LOG.warn("Open-Meteo no disponible; pausa de 30 s: {}", e.getClass().getSimpleName());
                return Optional.empty();
            } finally {
                consultando.set(false);
            }
        }
        return Optional.empty();
    }

    private void guardar(String clave, Guardado valor) {
        if (cache.size() >= 500) cache.clear();
        cache.put(clave, valor);
    }

    private RestClient cliente(PlazoConsulta plazo) {
        Duration restante = plazo.restante();
        if (restante.isZero()) throw new RespuestaClimaInvalida();
        var tiempos = new JdkClientHttpRequestFactory(transporte);
        // Spring cancela la petición y cierra el cuerpo al vencer este plazo total.
        tiempos.setReadTimeout(restante);
        return RestClient.builder().requestFactory(tiempos).build();
    }

    private Optional<Pronostico> consultar(String ciudad, PlazoConsulta plazo) {
        Map<?, ?> lugares = cliente(plazo).get()
                .uri(geocodificacion + "/v1/search?name={nombre}&count=1&language=es&countryCode=PE", ciudad)
                .retrieve().body(Map.class);
        if (lugares == null) throw new RespuestaClimaInvalida();
        if (!lugares.containsKey("results")) return Optional.empty();
        if (!(lugares.get("results") instanceof List<?> lista)) throw new RespuestaClimaInvalida();
        if (lista.isEmpty()) return Optional.empty();
        if (!(lista.getFirst() instanceof Map<?, ?> lugar)
                || !(lugar.get("latitude") instanceof Number lat) || !(lugar.get("longitude") instanceof Number lon)
                || !(lugar.get("name") instanceof String nombre) || nombre.isBlank()
                || !Double.isFinite(lat.doubleValue()) || Math.abs(lat.doubleValue()) > 90
                || !Double.isFinite(lon.doubleValue()) || Math.abs(lon.doubleValue()) > 180) {
            throw new RespuestaClimaInvalida();
        }
        Map<?, ?> respuesta = cliente(plazo).get()
                .uri(pronostico + "/v1/forecast?latitude={lat}&longitude={lon}&daily=precipitation_sum"
                        + "&forecast_days=7&timezone=America/Lima", lat.doubleValue(), lon.doubleValue())
                .retrieve().body(Map.class);
        if (respuesta == null || !(respuesta.get("daily") instanceof Map<?, ?> diario)
                || !(diario.get("precipitation_sum") instanceof List<?> lluvias) || lluvias.size() != 7) {
            throw new RespuestaClimaInvalida();
        }
        int dias = 0;
        for (Object valor : lluvias) {
            if (!(valor instanceof Number n) || !Double.isFinite(n.doubleValue()) || n.doubleValue() < 0) {
                throw new RespuestaClimaInvalida();
            }
            if (n.doubleValue() >= LLUVIA_MM) dias++;
        }
        return Optional.of(new Pronostico(nombre, dias));
    }

    @PreDestroy
    public void cerrar() {
        transporte.shutdownNow();
    }

    private static class RespuestaClimaInvalida extends RuntimeException { }
}
