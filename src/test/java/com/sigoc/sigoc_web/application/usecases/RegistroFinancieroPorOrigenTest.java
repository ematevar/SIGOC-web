package com.sigoc.sigoc_web.application.usecases;
import com.sigoc.sigoc_web.modules.abastecimiento.domain.models.Material;
import com.sigoc.sigoc_web.modules.finanzas.application.usecases.RegistrarFinanzasPorOrigen;
import com.sigoc.sigoc_web.modules.finanzas.domain.models.Egreso;
import com.sigoc.sigoc_web.modules.finanzas.domain.models.Ingreso;
import com.sigoc.sigoc_web.modules.finanzas.domain.ports.out.EgresoPort;
import com.sigoc.sigoc_web.modules.finanzas.domain.ports.out.IngresoPort;
import com.sigoc.sigoc_web.domain.models.*;
import com.sigoc.sigoc_web.modules.finanzas.api.RegistroFinancieroPorOrigen.*;
import com.sigoc.sigoc_web.domain.ports.out.*;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import java.math.BigDecimal;
import java.time.LocalDate;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class RegistroFinancieroPorOrigenTest {
    final IngresoPort ingresos=mock(IngresoPort.class);
    final EgresoPort egresos=mock(EgresoPort.class);
    final RegistrarFinanzasPorOrigen registro=new RegistrarFinanzasPorOrigen(ingresos,egresos);
    final LocalDate fecha=LocalDate.of(2026,10,15);
    @Test void compraConservaFechaConceptoMontoYOrigen(){
        when(egresos.guardar(any())).thenAnswer(i->{Egreso e=i.getArgument(0);e.setIdEgreso(99);return e;});
        assertEquals(99,registro.registrarCompra(new Compra(1,2,fecha,"Factura","F-123",new BigDecimal("25.50"))));
        var a=ArgumentCaptor.forClass(Egreso.class);verify(egresos).guardar(a.capture());var e=a.getValue();
        assertEquals(1,e.getIdObra());assertEquals(2,e.getIdCompra());assertNull(e.getIdCierre());
        assertEquals(fecha,e.getFecha());assertEquals("Material",e.getTipoEgreso());assertEquals("Compra Factura F-123",e.getConcepto());
        assertEquals(new BigDecimal("25.50"),e.getMonto());assertTrue(e.isActivo());verifyNoInteractions(ingresos);
    }
    @Test void planillaConservaHastaDiasTruncamientoYOrigen(){
        when(egresos.guardar(any())).thenAnswer(i->{Egreso e=i.getArgument(0);e.setIdEgreso(88);return e;});
        String nombre="N".repeat(200);String concepto="Planilla "+fecha.minusDays(2)+" al "+fecha+": "+nombre+" (3d)";
        assertEquals(88,registro.registrarPlanilla(new Planilla(1,3,fecha.minusDays(2),fecha,nombre,3,new BigDecimal("300.00"))));
        var a=ArgumentCaptor.forClass(Egreso.class);verify(egresos).guardar(a.capture());var e=a.getValue();
        assertEquals(3,e.getIdCierre());assertNull(e.getIdCompra());assertEquals(fecha,e.getFecha());
        assertEquals("Planilla",e.getTipoEgreso());assertEquals(concepto.substring(0,150),e.getConcepto());
        assertEquals(new BigDecimal("300.00"),e.getMonto());assertTrue(e.isActivo());verifyNoInteractions(ingresos);
    }
    @Test void pagoConservaReferenciaFechaYConceptoSinReglasDeIngresoManual(){
        when(ingresos.guardar(any())).thenAnswer(i->{Ingreso e=i.getArgument(0);e.setIdIngreso(77);return e;});
        assertEquals(77,registro.registrarPagoAprobado(new PagoAprobado(1,4,fecha,"P".repeat(180),new BigDecimal("118.00"))));
        var a=ArgumentCaptor.forClass(Ingreso.class);verify(ingresos).guardar(a.capture());var e=a.getValue();
        assertEquals(1,e.getIdObra());assertEquals(4,e.getIdPago());assertEquals(fecha,e.getFecha());
        assertEquals("P".repeat(150),e.getConcepto());assertEquals(new BigDecimal("118.00"),e.getMonto());
        assertTrue(e.isActivo());verifyNoInteractions(egresos);
    }
}
