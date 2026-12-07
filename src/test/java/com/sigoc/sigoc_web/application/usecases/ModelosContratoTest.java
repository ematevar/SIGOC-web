package com.sigoc.sigoc_web.application.usecases;

import com.sigoc.sigoc_web.read.reportes.domain.ports.out.ModelosAnaliticosPort.Muestra;
import com.sigoc.sigoc_web.read.reportes.domain.ports.out.ModelosAnaliticosPort.Tendencia;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ModelosContratoTest {
    @Test
    void muestrasSeComparanPorContenidoYNoPermitenModificarElVector() {
        double[] original = {1, 2};
        var muestra = new Muestra("1", original);
        original[0] = 99;
        muestra.valores()[1] = 99;
        var igual = new Muestra("1", new double[]{1, 2});
        assertEquals(igual, muestra);
        assertEquals(igual.hashCode(), muestra.hashCode());
        assertTrue(muestra.toString().contains("[1.0, 2.0]"));
        assertNotEquals(new Muestra("2", new double[]{1, 2}), muestra);
    }

    @Test
    void pronosticosConservanSuContenidoAlEntregarseAlConsumidor() {
        double[] valores = {10, 20};
        var tendencia = new Tendencia("caja", 1, valores);
        valores[0] = 999;
        tendencia.pronostico()[1] = 999;
        var igual = new Tendencia("caja", 1, new double[]{10, 20});
        assertEquals(igual, tendencia);
        assertEquals(igual.hashCode(), tendencia.hashCode());
        assertTrue(tendencia.toString().contains("[10.0, 20.0]"));
        assertNotEquals(new Tendencia("caja", 2, new double[]{10, 20}), tendencia);
    }
}
