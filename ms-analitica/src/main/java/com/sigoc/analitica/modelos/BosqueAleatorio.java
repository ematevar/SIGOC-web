package com.sigoc.analitica.modelos;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

/**
 * Random Forest de clasificación binaria (Breiman, 2001): árboles CART con índice Gini,
 * muestreo con reemplazo y un subconjunto aleatorio de variables en cada división.
 */
public final class BosqueAleatorio {

    private record Nodo(int variable, double corte, Nodo menor, Nodo mayor, double probabilidad) {
        boolean hoja() {
            return menor == null;
        }
    }

    private final List<Nodo> arboles;

    private BosqueAleatorio(List<Nodo> arboles) {
        this.arboles = arboles;
    }

    public static BosqueAleatorio entrenar(double[][] x, boolean[] y, int cantidad, int profundidad,
                                           int minimoHoja, long semilla) {
        Random azar = new Random(semilla);
        int variables = x[0].length;
        int porDivision = Math.max(1, (int) Math.round(Math.sqrt(variables)));
        List<Nodo> arboles = new ArrayList<>(cantidad);
        for (int a = 0; a < cantidad; a++) {
            Integer[] muestra = new Integer[x.length];
            for (int i = 0; i < muestra.length; i++) {
                muestra[i] = azar.nextInt(x.length);
            }
            arboles.add(crecer(x, y, muestra, profundidad, minimoHoja, porDivision, azar));
        }
        return new BosqueAleatorio(arboles);
    }

    /** Promedio de la fracción positiva de la hoja en la que cae la muestra, entre 0 y 1. */
    public double probabilidad(double[] muestra) {
        double suma = 0;
        for (Nodo nodo : arboles) {
            while (!nodo.hoja()) {
                nodo = muestra[nodo.variable()] <= nodo.corte() ? nodo.menor() : nodo.mayor();
            }
            suma += nodo.probabilidad();
        }
        return suma / arboles.size();
    }

    private static Nodo crecer(double[][] x, boolean[] y, Integer[] filas, int profundidad, int minimoHoja,
                               int porDivision, Random azar) {
        int positivos = 0;
        for (int fila : filas) {
            if (y[fila]) positivos++;
        }
        double fraccion = (double) positivos / filas.length;
        if (profundidad == 0 || positivos == 0 || positivos == filas.length || filas.length < 2 * minimoHoja) {
            return new Nodo(-1, 0, null, null, fraccion);
        }

        int[] candidatas = new int[x[0].length];
        for (int i = 0; i < candidatas.length; i++) candidatas[i] = i;
        for (int i = 0; i < porDivision; i++) {
            int j = i + azar.nextInt(candidatas.length - i);
            int t = candidatas[i];
            candidatas[i] = candidatas[j];
            candidatas[j] = t;
        }

        int mejorVariable = -1;
        double mejorCorte = 0;
        double mejorImpureza = Double.MAX_VALUE;
        for (int c = 0; c < porDivision; c++) {
            int variable = candidatas[c];
            Arrays.sort(filas, Comparator.comparingDouble(f -> x[f][variable]));
            int izquierda = 0;
            for (int i = 0; i < filas.length - 1; i++) {
                if (y[filas[i]]) izquierda++;
                int n = i + 1;
                if (n < minimoHoja || filas.length - n < minimoHoja || x[filas[i]][variable] == x[filas[i + 1]][variable]) {
                    continue;
                }
                double impureza = n * gini((double) izquierda / n)
                        + (filas.length - n) * gini((double) (positivos - izquierda) / (filas.length - n));
                if (impureza < mejorImpureza) {
                    mejorImpureza = impureza;
                    mejorVariable = variable;
                    mejorCorte = (x[filas[i]][variable] + x[filas[i + 1]][variable]) / 2;
                }
            }
        }
        if (mejorVariable < 0) {
            return new Nodo(-1, 0, null, null, fraccion);
        }
        int variable = mejorVariable;
        double corte = mejorCorte;
        Integer[] menores = Arrays.stream(filas).filter(f -> x[f][variable] <= corte).toArray(Integer[]::new);
        Integer[] mayores = Arrays.stream(filas).filter(f -> x[f][variable] > corte).toArray(Integer[]::new);
        return new Nodo(variable, corte,
                crecer(x, y, menores, profundidad - 1, minimoHoja, porDivision, azar),
                crecer(x, y, mayores, profundidad - 1, minimoHoja, porDivision, azar), fraccion);
    }

    private static double gini(double p) {
        return 2 * p * (1 - p);
    }
}
