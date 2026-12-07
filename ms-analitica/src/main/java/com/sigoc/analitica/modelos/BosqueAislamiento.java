package com.sigoc.analitica.modelos;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/**
 * Isolation Forest (Liu, Ting y Zhou, 2008): lo atípico se aísla con menos cortes
 * aleatorios. Se ajusta sobre los mismos registros que evalúa, sin datos de entrenamiento.
 */
public final class BosqueAislamiento {

    private static final int ARBOLES = 100;
    private static final int MUESTRA = 256;
    public static final double UMBRAL = 0.6;

    private record Nodo(int variable, double corte, Nodo menor, Nodo mayor, int tamano) {
    }

    /** @param variable índice de la variable que más se aleja de lo habitual */
    public record Resultado(double puntaje, boolean atipico, int variable) {
    }

    private BosqueAislamiento() {
    }

    public static List<Resultado> evaluar(double[][] x, long semilla) {
        Random azar = new Random(semilla);
        int n = x.length;
        int muestra = Math.min(MUESTRA, n);
        int limite = (int) Math.ceil(Math.log(Math.max(2, muestra)) / Math.log(2));
        double[] caminos = new double[n];
        for (int a = 0; a < ARBOLES; a++) {
            int[] indices = new int[n];
            for (int i = 0; i < n; i++) indices[i] = i;
            List<double[]> filas = new ArrayList<>(muestra);
            for (int i = 0; i < muestra; i++) {
                int j = i + azar.nextInt(n - i);
                int t = indices[i];
                indices[i] = indices[j];
                indices[j] = t;
                filas.add(x[indices[i]]);
            }
            Nodo raiz = crecer(filas, limite, azar);
            for (int i = 0; i < n; i++) caminos[i] += longitud(raiz, x[i]);
        }
        double normal = Math.max(1e-9, caminoMedio(muestra));
        double[][] distancias = distanciasRobustas(x);
        List<Resultado> resultados = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            double puntaje = Math.pow(2, -(caminos[i] / ARBOLES) / normal);
            int variable = 0;
            for (int v = 1; v < distancias[i].length; v++) {
                if (distancias[i][v] > distancias[i][variable]) variable = v;
            }
            // Sin diferencia en ninguna variable no hay anomalía, aunque el azar dé un puntaje alto.
            resultados.add(new Resultado(puntaje, puntaje >= UMBRAL && distancias[i][variable] > 0, variable));
        }
        return resultados;
    }

    private static Nodo crecer(List<double[]> filas, int profundidad, Random azar) {
        if (profundidad == 0 || filas.size() <= 1) {
            return new Nodo(-1, 0, null, null, filas.size());
        }
        int variables = filas.getFirst().length;
        List<Integer> utiles = new ArrayList<>();
        double[] minimos = new double[variables];
        double[] maximos = new double[variables];
        for (int v = 0; v < variables; v++) {
            minimos[v] = Double.MAX_VALUE;
            maximos[v] = -Double.MAX_VALUE;
            for (double[] fila : filas) {
                minimos[v] = Math.min(minimos[v], fila[v]);
                maximos[v] = Math.max(maximos[v], fila[v]);
            }
            if (maximos[v] > minimos[v]) utiles.add(v);
        }
        if (utiles.isEmpty()) {
            return new Nodo(-1, 0, null, null, filas.size());
        }
        int variable = utiles.get(azar.nextInt(utiles.size()));
        double corte = minimos[variable] + azar.nextDouble() * (maximos[variable] - minimos[variable]);
        List<double[]> menores = filas.stream().filter(f -> f[variable] < corte).toList();
        List<double[]> mayores = filas.stream().filter(f -> f[variable] >= corte).toList();
        return new Nodo(variable, corte, crecer(menores, profundidad - 1, azar),
                crecer(mayores, profundidad - 1, azar), filas.size());
    }

    private static double longitud(Nodo nodo, double[] fila) {
        int pasos = 0;
        while (nodo.menor() != null) {
            nodo = fila[nodo.variable()] < nodo.corte() ? nodo.menor() : nodo.mayor();
            pasos++;
        }
        return pasos + caminoMedio(nodo.tamano());
    }

    private static double caminoMedio(int n) {
        if (n <= 1) return 0;
        if (n == 2) return 1;
        return 2 * (Math.log(n - 1) + 0.5772156649) - 2.0 * (n - 1) / n;
    }

    /** Distancia a la mediana en unidades de desviación absoluta media, por variable. */
    private static double[][] distanciasRobustas(double[][] x) {
        double[][] distancias = new double[x.length][x[0].length];
        for (int v = 0; v < x[0].length; v++) {
            int variable = v;
            double[] columna = Arrays.stream(x).mapToDouble(f -> f[variable]).sorted().toArray();
            double mediana = columna[columna.length / 2];
            double dispersion = Arrays.stream(columna).map(c -> Math.abs(c - mediana)).average().orElse(0);
            for (int i = 0; i < x.length; i++) {
                distancias[i][v] = dispersion == 0 ? 0 : Math.abs(x[i][v] - mediana) / dispersion;
            }
        }
        return distancias;
    }
}
