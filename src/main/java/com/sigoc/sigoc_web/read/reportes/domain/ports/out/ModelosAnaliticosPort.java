package com.sigoc.sigoc_web.read.reportes.domain.ports.out;

import java.util.List;
import java.util.Map;
import java.time.Duration;

/** Modelos de ms-analitica. Solo viajan identificadores opacos y números. */
public interface ModelosAnaliticosPort {

    Map<String, Double> riesgoAtraso(List<FactoresObra> obras, Duration tiempoMaximo);

    Anomalias anomalias(List<Muestra> muestras, Duration tiempoMaximo);

    Map<String, Tendencia> tendencias(List<Muestra> series, int horizonte, Duration tiempoMaximo);

    default Map<String, Double> riesgoAtraso(List<FactoresObra> obras) {
        return riesgoAtraso(obras, Duration.ofSeconds(30));
    }

    default Anomalias anomalias(List<Muestra> muestras) {
        return anomalias(muestras, Duration.ofSeconds(30));
    }

    default Map<String, Tendencia> tendencias(List<Muestra> series, int horizonte) {
        return tendencias(series, horizonte, Duration.ofSeconds(30));
    }

    record FactoresObra(String id, double tiempo, double brecha, double asistencia, double lluvia) {
    }

    record Muestra(String id, double[] valores) {
    }

    record Anomalias(boolean suficiente, List<Anomalia> resultados) {
    }

    record Anomalia(String id, double puntaje, boolean atipico, int variable) {
    }

    record Tendencia(String id, double pendiente, double[] pronostico) {
    }
}
