package com.sigoc.analitica.modelos;

import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class ModelosTest {

    private static final RiesgoAtraso RIESGO = new RiesgoAtraso();

    @Test
    void elRiesgoCreceConLaBrechaLaInasistenciaYLaLluvia() {
        double sano = RIESGO.probabilidad(0.4, -0.05, 0.97, 0);
        double atrasado = RIESGO.probabilidad(0.8, 0.35, 0.60, 6);
        assertTrue(sano < 0.2, "sano=" + sano);
        assertTrue(atrasado > 0.8, "atrasado=" + atrasado);
        assertTrue(RIESGO.probabilidad(0.5, 0.25, 0.85, 2) > RIESGO.probabilidad(0.5, 0.0, 0.85, 2));
    }

    @Test
    void aprendeLaReglaSinteticaEnDatosQueNoVio() {
        var prueba = RiesgoAtraso.sinteticos(1000, 7);
        int aciertos = 0;
        for (int i = 0; i < 1000; i++) {
            double[] x = prueba.x()[i];
            if (RIESGO.probabilidad(x[0], x[1], x[2], x[3]) >= 0.5 == prueba.y()[i]) aciertos++;
        }
        // Mide el ajuste a datos sintéticos, no la precisión en obras reales.
        assertTrue(aciertos >= 800, "aciertos=" + aciertos);
    }

    @Test
    void aislaElRegistroDistintoYExplicaLaVariable() {
        Random azar = new Random(1);
        double[][] x = new double[60][];
        for (int i = 0; i < x.length; i++) x[i] = new double[]{azar.nextGaussian() * 0.1, azar.nextGaussian() * 0.1};
        x[17] = new double[]{0.05, 2.5};
        var resultados = BosqueAislamiento.evaluar(x, 42);
        assertTrue(resultados.get(17).atipico());
        assertEquals(1, resultados.get(17).variable());
        double mayor = resultados.stream().mapToDouble(BosqueAislamiento.Resultado::puntaje).max().orElseThrow();
        assertEquals(mayor, resultados.get(17).puntaje());
        assertTrue(resultados.stream().filter(BosqueAislamiento.Resultado::atipico).count() <= 6);
    }

    @Test
    void registrosIdenticosNoSonAnomalos() {
        double[][] x = new double[20][];
        for (int i = 0; i < x.length; i++) x[i] = new double[]{1, 1};
        assertTrue(BosqueAislamiento.evaluar(x, 42).stream().noneMatch(BosqueAislamiento.Resultado::atipico));
    }

    @Test
    void proyectaLaTendenciaSinValoresNegativos() {
        assertArrayEquals(new double[]{50, 60}, RegresionLineal.ajustar(new double[]{10, 20, 30, 40}, 2).pronostico(), 1e-9);
        assertArrayEquals(new double[]{0, 0}, RegresionLineal.ajustar(new double[]{30, 20, 10, 0}, 2).pronostico(), 1e-9);
        assertArrayEquals(new double[]{5}, RegresionLineal.ajustar(new double[]{5}, 1).pronostico(), 1e-9);
    }
}
