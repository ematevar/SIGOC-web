package com.sigoc.sigoc_web.modules.personal.domain.models;

import java.util.Arrays;
import java.util.List;

/** Vector facial de 128 dimensiones, inmutable y normalizado (norma L2 = 1). */
public final class EmbeddingFacial {

    public static final int DIMENSION = 128;

    private final float[] valores;

    public EmbeddingFacial(float[] crudo) {
        if (crudo == null || crudo.length != DIMENSION) {
            throw new IllegalArgumentException("El embedding facial debe tener " + DIMENSION + " dimensiones.");
        }
        double suma = 0;
        for (float v : crudo) {
            suma += (double) v * v;
        }
        if (!Double.isFinite(suma) || suma == 0) {
            throw new IllegalArgumentException("El embedding facial no es un vector válido.");
        }
        double norma = Math.sqrt(suma);
        valores = new float[DIMENSION];
        for (int i = 0; i < DIMENSION; i++) {
            valores[i] = (float) (crudo[i] / norma);
        }
    }

    /** Promedio normalizado de varias tomas de la misma persona. */
    public static EmbeddingFacial promedio(List<EmbeddingFacial> tomas) {
        if (tomas == null || tomas.isEmpty()) {
            throw new IllegalArgumentException("Se necesita al menos una toma para promediar.");
        }
        float[] suma = new float[DIMENSION];
        for (EmbeddingFacial toma : tomas) {
            for (int i = 0; i < DIMENSION; i++) {
                suma[i] += toma.valores[i];
            }
        }
        return new EmbeddingFacial(suma);
    }

    public double similitudCoseno(EmbeddingFacial otro) {
        double punto = 0;
        for (int i = 0; i < DIMENSION; i++) {
            punto += (double) valores[i] * otro.valores[i];
        }
        return Math.max(-1, Math.min(1, punto));
    }

    public float[] valores() {
        return valores.clone();
    }

    @Override
    public boolean equals(Object o) {
        return this == o || (o instanceof EmbeddingFacial e && Arrays.equals(valores, e.valores));
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(valores);
    }

    /** Nunca imprime el vector: es un dato biométrico. */
    @Override
    public String toString() {
        return "EmbeddingFacial[protegido]";
    }
}
