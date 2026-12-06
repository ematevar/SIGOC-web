package com.sigoc.analitica.modelos;

import org.springframework.stereotype.Component;

import java.util.Random;

/**
 * Riesgo de atraso de una obra. NO hay historial real suficiente: el bosque se entrena con
 * datos SINTÉTICOS de semilla fija generados por la regla documentada en {@link #regla}.
 * El resultado es orientativo y no mide precisión sobre obras reales.
 *
 * Variables: fracción del plazo transcurrida, brecha de avance (planificado - ejecutado,
 * de -1 a 1), tasa de asistencia (0 a 1) y días de lluvia pronosticados (0 a 7).
 */
@Component
public class RiesgoAtraso {

    private final BosqueAleatorio bosque;

    public RiesgoAtraso() {
        Datos datos = sinteticos(3000, 42);
        this.bosque = BosqueAleatorio.entrenar(datos.x(), datos.y(), 120, 8, 8, 42);
    }

    public double probabilidad(double tiempo, double brecha, double asistencia, double lluvia) {
        return bosque.probabilidad(new double[]{tiempo, brecha, asistencia, lluvia});
    }

    static final class Datos {
        private final double[][] x;
        private final boolean[] y;
        Datos(double[][] x, boolean[] y) { this.x = x; this.y = y; }
        double[][] x() { return x; }
        boolean[] y() { return y; }
    }

    static Datos sinteticos(int n, long semilla) {
        Random azar = new Random(semilla);
        double[][] x = new double[n][];
        boolean[] y = new boolean[n];
        for (int i = 0; i < n; i++) {
            double tiempo = azar.nextDouble() * 1.3;
            double brecha = azar.nextDouble() * 0.8 - 0.2;
            double asistencia = 0.4 + azar.nextDouble() * 0.6;
            double lluvia = azar.nextInt(8);
            x[i] = new double[]{tiempo, brecha, asistencia, lluvia};
            y[i] = azar.nextDouble() < regla(tiempo, brecha, asistencia, lluvia);
        }
        return new Datos(x, y);
    }

    /** Supuesto de dominio: pesa sobre todo la brecha; luego plazo agotado, inasistencia y lluvia. */
    static double regla(double tiempo, double brecha, double asistencia, double lluvia) {
        double z = -2.2 + 12 * brecha + 4 * (0.85 - asistencia) + 0.25 * lluvia + 1.5 * (tiempo - 0.5);
        return 1 / (1 + Math.exp(-z));
    }
}
