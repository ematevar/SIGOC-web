package com.sigoc.sigoc_web.domain.services;
import com.sigoc.sigoc_web.modules.obras.domain.models.AvancePartida;
import com.sigoc.sigoc_web.modules.obras.domain.models.Partida;
import com.sigoc.sigoc_web.modules.obras.domain.services.CalculoAvance;
import com.sigoc.sigoc_web.domain.models.*;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class CalculoAvanceTest {
    private final LocalDate corte=LocalDate.of(2026,10,15);
    private Partida p(int id,String peso){return new Partida(id,1,"P","m",BigDecimal.TEN,new BigDecimal(peso),true,null);}
    private AvancePartida a(Integer id,int partida,LocalDate fecha,String pct){
        return new AvancePartida(id,partida,fecha,new BigDecimal(pct),null,1,true,null);
    }
    @Test void vacioYPartidaSinAvanceConservanEscalaDos(){
        assertEquals(new BigDecimal("0.00"),CalculoAvance.actual(List.of(),Map.of()));
        assertEquals(new BigDecimal("0.00"),CalculoAvance.valorizacionACorte(List.of(p(1,"100")),List.of(),corte));
    }
    @Test void corteInclusivoDesempataPorIdYExcluyeFuturo(){
        var partidas=List.of(p(1,"100"));
        var avances=List.of(a(1,1,corte,"20"),a(4,1,corte,"30"),a(9,1,corte.plusDays(1),"90"),a(20,1,corte.minusDays(1),"10"));
        assertEquals(new BigDecimal("30.00"),CalculoAvance.valorizacionACorte(partidas,avances,corte));
        assertEquals(new BigDecimal("90.00"),CalculoAvance.actual(partidas,Map.of(1,new BigDecimal("90"))));
    }
    @Test void identificadorNuloPierdeFrenteAlPersistidoEnLaMismaFecha(){
        assertEquals(new BigDecimal("40.00"),CalculoAvance.valorizacionACorte(List.of(p(1,"100")),
                List.of(a(null,1,corte,"90"),a(2,1,corte,"40")),corte));
    }
    @Test void aportesDePartidasFueraDeLaSeleccionNoSeSuman(){
        assertEquals(new BigDecimal("5.00"),CalculoAvance.valorizacionACorte(List.of(p(1,"25")),
                List.of(a(1,1,corte,"20"),a(2,2,corte,"100")),corte));
    }
    @Test void redondeoPorPropositoNoSeHomogeneizaIncidentalmente(){
        var partidas=List.of(p(1,"0.01"),p(2,"0.01"),p(3,"99.98"));
        var pct=new BigDecimal("24.50");
        assertEquals(new BigDecimal("0.00"),CalculoAvance.actual(partidas,Map.of(1,pct,2,pct)));
        assertEquals(new BigDecimal("0.01"),CalculoAvance.valorizacionACorte(partidas,
                List.of(a(1,1,corte,"24.50"),a(2,2,corte,"24.50")),corte));
    }
}
