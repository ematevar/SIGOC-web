package com.sigoc.sigoc_web.modules.reportes;
import com.sigoc.sigoc_web.read.reportes.domain.services.CalculoCobertura;
import com.sigoc.sigoc_web.read.reportes.domain.ports.out.DatosCobertura;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
class CalculoCoberturaTest {
    private static BigDecimal n(String s){return new BigDecimal(s);}
    @Test void sieteDiasCalendarioDemandaMenosStockYCostoConsolidado(){
        var r=CalculoCobertura.calcular(List.of(new DatosCobertura(1,"Cemento","bolsa",n("4"),n("14"),n("20"),n("5"))),LocalDate.of(2026,12,7));
        var m=r.materiales().getFirst();
        assertEquals(0,n("2").compareTo(m.promedioDiario()));assertEquals(n("2.00"),m.diasCobertura());
        assertEquals(n("16.00"),m.cantidadComprar());assertEquals(n("80.00"),r.totalSoles());
    }
    @Test void sinConsumoNoInventaCoberturaYConStockSuficienteNoCompra(){
        var r=CalculoCobertura.calcular(List.of(new DatosCobertura(1,"Arena","m3",n("20"),n("0"),n("10"),n("5"))),LocalDate.now());
        assertNull(r.materiales().getFirst().diasCobertura());assertEquals(n("0.00"),r.totalSoles());
    }
    @Test void faltaDeCostoNoSeDisfrazaDeCompraGratuita(){
        var r=CalculoCobertura.calcular(List.of(new DatosCobertura(1,"Sin costo","u",n("0"),n("0"),n("10"),null)),LocalDate.now());
        assertNull(r.totalSoles());
    }
}
