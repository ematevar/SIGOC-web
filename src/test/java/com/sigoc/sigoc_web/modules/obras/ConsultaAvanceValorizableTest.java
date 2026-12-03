package com.sigoc.sigoc_web.modules.obras;
import com.sigoc.sigoc_web.modules.obras.application.ConsultaAvanceValorizable;
import com.sigoc.sigoc_web.modules.obras.domain.ports.out.*;
import com.sigoc.sigoc_web.modules.obras.domain.models.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.time.LocalDate;
import java.math.BigDecimal;
import java.util.List;
class ConsultaAvanceValorizableTest {
 @Test void leeCadaColeccionUnaSolaVezYConservaElCalculo(){
  var p=mock(PartidaPort.class);var a=mock(AvancePartidaPort.class);var partida=new Partida();partida.setIdPartida(1);partida.setPesoPresupuestal(new BigDecimal("100"));
  var avance=mock(AvancePartida.class);var corte=LocalDate.of(2026,11,30);when(avance.getIdPartida()).thenReturn(1);when(avance.getFechaReporte()).thenReturn(corte);when(avance.getPorcentajeAvance()).thenReturn(new BigDecimal("50"));
  when(p.findActivasByObra(7)).thenReturn(List.of(partida));when(a.findActivosByObra(7)).thenReturn(List.of(avance));
  var resultado=new ConsultaAvanceValorizable(p,a).resumenACorte(7,corte);assertEquals(1,resultado.partidas());assertEquals(new BigDecimal("50.00"),resultado.porcentaje());
  verify(p,times(1)).findActivasByObra(7);verify(a,times(1)).findActivosByObra(7);verifyNoMoreInteractions(p,a);
 }
 @Test void obraSinPartidasNoLeeAvances(){var p=mock(PartidaPort.class);var a=mock(AvancePartidaPort.class);when(p.findActivasByObra(7)).thenReturn(List.of());assertEquals(0,new ConsultaAvanceValorizable(p,a).resumenACorte(7,LocalDate.of(2026,11,30)).partidas());verifyNoInteractions(a);}
}
