package com.sigoc.sigoc_web.read.reportes.infrastructure.adapters;

import com.sigoc.sigoc_web.read.reportes.domain.ports.out.ClimaPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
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
    private final RestClient http;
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
        var tiempos = new SimpleClientHttpRequestFactory();
        tiempos.setConnectTimeout(Duration.ofSeconds(3));
        tiempos.setReadTimeout(Duration.ofSeconds(5));
        this.http = RestClient.builder().requestFactory(tiempos).build();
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
    public Optional<Pronostico> lluviaProximaSemana(String ubicacion) {
        if (!habilitado) {
            return Optional.empty();
        }
        for (String ciudad : ciudades(ubicacion)) {
            String clave = ciudad.toLowerCase(Locale.ROOT);
            Guardado guardado = cache.get(clave);
            if (guardado == null || !reloj.instant().isBefore(guardado.hasta())) {
                try {
                    guardado = new Guardado(reloj.instant().plus(VIGENCIA), consultar(ciudad));
                } catch (RestClientException | ClassCastException e) {
                    LOG.warn("Open-Meteo no disponible: {}", e.getClass().getSimpleName());
                    return Optional.empty();
                }
                if (cache.size() >= 500) cache.clear();
                cache.put(clave, guardado);
            }
            if (guardado.valor().isPresent()) {
                return guardado.valor();
            }
        }
        return Optional.empty();
    }

    private Optional<Pronostico> consultar(String ciudad) {
        Map<?, ?> lugares = http.get()
                .uri(geocodificacion + "/v1/search?name={nombre}&count=1&language=es&countryCode=PE", ciudad)
                .retrieve().body(Map.class);
        if (lugares == null || !(lugares.get("results") instanceof List<?> lista) || lista.isEmpty()) {
            return Optional.empty();
        }
        Map<?, ?> lugar = (Map<?, ?>) lista.getFirst();
        double latitud = ((Number) lugar.get("latitude")).doubleValue();
        double longitud = ((Number) lugar.get("longitude")).doubleValue();
        Map<?, ?> respuesta = http.get()
                .uri(pronostico + "/v1/forecast?latitude={lat}&longitude={lon}&daily=precipitation_sum"
                        + "&forecast_days=7&timezone=America/Lima", latitud, longitud)
                .retrieve().body(Map.class);
        if (respuesta == null || !(respuesta.get("daily") instanceof Map<?, ?> diario)
                || !(diario.get("precipitation_sum") instanceof List<?> lluvias)) {
            return Optional.empty();
        }
        int dias = (int) lluvias.stream()
                .filter(v -> v instanceof Number n && n.doubleValue() >= LLUVIA_MM).count();
        return Optional.of(new Pronostico(String.valueOf(lugar.get("name")), dias));
    }
}
