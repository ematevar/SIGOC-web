package com.sigoc.sigoc_web.modules.reportes;

import com.sigoc.sigoc_web.read.reportes.domain.services.CalculoEvm;
import com.sigoc.sigoc_web.read.reportes.domain.ports.out.DatosEvm;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class CalculoEvmTest {
    private static BigDecimal n(String v) {return new BigDecimal(v);}
    private static LocalDate d(int dia) {return LocalDate.of(2026,12,dia);}
    private DatosEvm datos() {
        return new DatosEvm(List.of(new DatosEvm.Obra(1,"Obra",n("10000"),d(1),d(20))),
                List.of(new DatosEvm.Partida(10,1,"Cimentación",n("60"),d(1),d(10),false),
                        new DatosEvm.Partida(20,1,"Estructura",n("40"),d(11),d(20),false)),
                List.of(new DatosEvm.Avance(1,10,d(5),n("25"))),
                List.of(new DatosEvm.Costo(1,10,d(4),"Material",n("1000")),
                        new DatosEvm.Costo(1,null,d(5),"Planilla",n("500"))));
    }
    @Test void ponderaFechasDeCadaPartidaYUsaEgresosSinDuplicarlos() {
        var tablero = CalculoEvm.calcular(datos(),d(5),n("2.10"));
        var obra = tablero.obras().getFirst(); var i = obra.indicadores();
        assertEquals(n("3000.00"),i.pv());
        assertEquals(n("1500.00"),i.ev());
        assertEquals(n("2050.00"),i.ac());
        assertEquals(0,n("0.5").compareTo(i.spi()));
        assertEquals(n("1050.00"),obra.costosSinImputar());
        assertTrue(obra.partidas().getFirst().indicadores().provisional());
        assertFalse(i.provisional());
        assertEquals(20,i.diasAtraso());
        assertEquals(i.pv(),obra.curva().getLast().pv());
        assertEquals(i.ac(),obra.curva().getLast().ac());
    }
    @Test void cambiaFactorSoloEnPlanillaYSinReescribirImportes() {
        var t = CalculoEvm.calcular(datos(),d(5),n("1.50"));
        assertEquals(n("1750.00"),t.global().ac());
        assertEquals(n("500"),datos().costos().getLast().monto());
    }
    @Test void sinBaseDevuelveIndicesNulosEnLugarDeCerosEnganosos() {
        var t = CalculoEvm.calcular(datos(),d(1),n("2.10"));
        assertNull(t.global().cpi()); assertNull(t.global().eac());
        assertEquals(n("0.00"),t.global().ac());
        assertNull(CalculoEvm.indicadores(n("100"),n("0"),n("0"),n("0"),10,false).spi());
    }
    @Test void proyectaCostoAlCierreYVariacionConCpi() {
        var i = CalculoEvm.indicadores(n("10000"),n("5000"),n("4000"),n("5000"),20,false);
        assertEquals(n("12500.00"),i.eac()); assertEquals(n("-2500.00"),i.variacionTermino());
    }
    @Test void noInventaPlanParaPartidasSinFechas() {
        var datos = datos();
        var incompletos = new DatosEvm(datos.obras(),List.of(new DatosEvm.Partida(10,1,"Sin fechas",n("100"),null,null,false)),datos.avances(),datos.costos());
        var o = CalculoEvm.calcular(incompletos,d(5),n("2.10")).obras().getFirst();
        assertEquals(n("0.00"),o.indicadores().pv()); assertTrue(o.indicadores().provisional());
        assertEquals(n("100.00"),o.pesoSinProgramar());
    }
    @Test void unSoloDiaEsCienAlCierreDelDiaYFueraDelRangoSeAcota() {
        assertEquals(0,n("100").compareTo(CalculoEvm.plan(d(5),d(5),d(5))));
        assertEquals(0,n("100").compareTo(CalculoEvm.plan(d(5),d(5),d(8))));
        assertEquals(0,n("0").compareTo(CalculoEvm.plan(d(5),d(5),d(4))));
    }
    @Test void agregaAntesDeRedondearYLaCurvaCoincideConElCorte() {
        var partidas=List.of(new DatosEvm.Partida(1,1,"A",n("33.33"),d(1),d(5),false),
                new DatosEvm.Partida(2,1,"B",n("33.33"),d(1),d(5),false),new DatosEvm.Partida(3,1,"C",n("33.34"),d(1),d(5),false));
        var datos=new DatosEvm(List.of(new DatosEvm.Obra(1,"Obra",n("100.01"),d(1),d(5))),partidas,List.of(),List.of());
        var o=CalculoEvm.calcular(datos,d(5),n("2.10")).obras().getFirst();
        assertEquals(n("100.01"),o.indicadores().pv());assertEquals(o.indicadores().pv(),o.curva().getLast().pv());
    }
    @Test void historialesLargosTienenMuestreoAcotadoYConservanElCorteExacto() {
        LocalDate inicio=LocalDate.of(2020,1,1),corte=LocalDate.of(2026,12,7);
        var partidas=new java.util.ArrayList<DatosEvm.Partida>();var avances=new java.util.ArrayList<DatosEvm.Avance>();
        for(int p=1;p<=100;p++) {
            partidas.add(new DatosEvm.Partida(p,1,"Partida "+p,n("1"),inicio,corte,false));
            for(int a=1;a<=10;a++)avances.add(new DatosEvm.Avance(p*100+a,p,inicio.plusDays(a*20),BigDecimal.valueOf(a*10L)));
        }
        var datos=new DatosEvm(List.of(new DatosEvm.Obra(1,"Obra",n("100000"),inicio,corte)),partidas,avances,List.of());
        var o=CalculoEvm.calcular(datos,corte,n("2.10")).obras().getFirst();
        assertTrue(o.curva().size()<=401);assertEquals(corte,o.curva().getLast().fecha());
        assertEquals(n("100000.00"),o.curva().getLast().ev());
    }
}
