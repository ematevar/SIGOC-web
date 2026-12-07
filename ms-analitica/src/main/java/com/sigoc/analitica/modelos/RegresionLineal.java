package com.sigoc.analitica.modelos;

/** Tendencia por mínimos cuadrados sobre periodos consecutivos. */
public final class RegresionLineal {

    public record Tendencia(double pendiente, double[] pronostico) {
        public Tendencia { pronostico = pronostico == null ? null : pronostico.clone(); }
        @Override public double[] pronostico() { return pronostico == null ? null : pronostico.clone(); }
        @Override public boolean equals(Object objeto) {
            return objeto instanceof Tendencia otro && Double.compare(pendiente, otro.pendiente) == 0 && java.util.Arrays.equals(pronostico, otro.pronostico);
        }
        @Override public int hashCode() { return java.util.Objects.hash(pendiente, java.util.Arrays.hashCode(pronostico)); }
        @Override public String toString() { return "Tendencia[" + "pendiente=" + pendiente + ", " + "pronostico=" + java.util.Arrays.toString(pronostico) + "]"; }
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
