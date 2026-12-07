package com.sigoc.analitica;

import com.sigoc.analitica.modelos.RegresionLineal;
import com.sigoc.analitica.web.AnaliticaController.Muestra;
import com.sigoc.analitica.web.AnaliticaController.Pronostico;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ContratosVectoresTest {
    @Test
    void elContratoHttpEsInmutableYComparaContenido() {
        double[] valores = {1, 2};
        var muestra = new Muestra("1", valores);
        valores[0] = 99;
        muestra.valores()[1] = 99;
        var igual = new Muestra("1", new double[]{1, 2});
        assertEquals(igual, muestra);
        assertEquals(igual.hashCode(), muestra.hashCode());
        var pronostico = new Pronostico("1", 1, new double[]{2, 3});
        pronostico.pronostico()[0] = 99;
        var otro = new Pronostico("1", 1, new double[]{2, 3});
        assertEquals(otro, pronostico);
        assertEquals(otro.hashCode(), pronostico.hashCode());
    }

    @Test
    void elResultadoDeRegresionNoExponeSuArregloInterno() {
        var resultado = RegresionLineal.ajustar(new double[]{1, 2, 3}, 2);
        resultado.pronostico()[0] = 99;
        var esperado = new RegresionLineal.Tendencia(1, new double[]{4, 5});
        assertEquals(esperado, resultado);
        assertEquals(esperado.hashCode(), resultado.hashCode());
        assertTrue(resultado.toString().contains("[4.0, 5.0]"));
    }
}
