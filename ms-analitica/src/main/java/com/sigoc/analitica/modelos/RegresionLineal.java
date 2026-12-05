package com.sigoc.analitica.modelos;

/** Tendencia por mínimos cuadrados sobre periodos consecutivos. */
public final class RegresionLineal {

    public record Tendencia(double pendiente, double[] pronostico) {
    }

    private RegresionLineal() {
    }

    /** Los pronósticos nunca bajan de cero: son cantidades o montos. */
    public static Tendencia ajustar(double[] valores, int horizonte) {
        int n = valores.length;
        double mediaX = (n - 1) / 2.0;
        double mediaY = 0;
        for (double v : valores) mediaY += v / n;
        double numerador = 0;
        double denominador = 0;
        for (int i = 0; i < n; i++) {
            numerador += (i - mediaX) * (valores[i] - mediaY);
            denominador += (i - mediaX) * (i - mediaX);
        }
        double pendiente = denominador == 0 ? 0 : numerador / denominador;
        double[] pronostico = new double[horizonte];
        for (int h = 0; h < horizonte; h++) {
            pronostico[h] = Math.max(0, mediaY + pendiente * (n + h - mediaX));
        }
        return new Tendencia(pendiente, pronostico);
    }
}
