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

    public record Muestra(String id, double[] valores) {
        public Muestra { valores = valores == null ? null : valores.clone(); }
        @Override public double[] valores() { return valores == null ? null : valores.clone(); }
        @Override public boolean equals(Object objeto) {
            return objeto instanceof Muestra otro && java.util.Objects.equals(id, otro.id) && java.util.Arrays.equals(valores, otro.valores);
        }
        @Override public int hashCode() { return java.util.Objects.hash(id, java.util.Arrays.hashCode(valores)); }
        @Override public String toString() { return "Muestra[" + "id=" + id + ", " + "valores=" + java.util.Arrays.toString(valores) + "]"; }
    }

    record Anomalias(boolean suficiente, List<Anomalia> resultados) {
    }

    record Anomalia(String id, double puntaje, boolean atipico, int variable) {
    }

    public record Tendencia(String id, double pendiente, double[] pronostico) {
        public Tendencia { pronostico = pronostico == null ? null : pronostico.clone(); }
        @Override public double[] pronostico() { return pronostico == null ? null : pronostico.clone(); }
        @Override public boolean equals(Object objeto) {
            return objeto instanceof Tendencia otro && java.util.Objects.equals(id, otro.id) && Double.compare(pendiente, otro.pendiente) == 0 && java.util.Arrays.equals(pronostico, otro.pronostico);
        }
        @Override public int hashCode() { return java.util.Objects.hash(id, pendiente, java.util.Arrays.hashCode(pronostico)); }
        @Override public String toString() { return "Tendencia[" + "id=" + id + ", " + "pendiente=" + pendiente + ", " + "pronostico=" + java.util.Arrays.toString(pronostico) + "]"; }
    }
}
