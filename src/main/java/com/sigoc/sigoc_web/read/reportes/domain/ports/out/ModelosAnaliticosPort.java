package com.sigoc.sigoc_web.read.reportes.domain.ports.out;

import java.util.List;
import java.util.Map;

/** Modelos de ms-analitica. Solo viajan identificadores opacos y números. */
public interface ModelosAnaliticosPort {

    Map<String, Double> riesgoAtraso(List<FactoresObra> obras);

    Anomalias anomalias(List<Muestra> muestras);

    Map<String, Tendencia> tendencias(List<Muestra> series, int horizonte);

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
