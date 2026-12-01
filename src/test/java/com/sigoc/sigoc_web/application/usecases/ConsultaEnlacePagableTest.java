package com.sigoc.sigoc_web.application.usecases;
import com.sigoc.sigoc_web.modules.cobranza.application.usecases.ConsultaEnlacePagable;
import com.sigoc.sigoc_web.modules.cobranza.application.usecases.IntentosPago;
import com.sigoc.sigoc_web.modules.cobranza.domain.models.Comprobante;
import com.sigoc.sigoc_web.modules.cobranza.domain.models.Valorizacion;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.ComprobantePort;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.PagoPort;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.ValorizacionPort;
import com.sigoc.sigoc_web.modules.obras.domain.models.Obra;
import com.sigoc.sigoc_web.fixtures.PuentesObrasPrueba;
import com.sigoc.sigoc_web.support.clientes.domain.models.Cliente;
import com.sigoc.sigoc_web.shared.kernel.exceptions.RecursoNoEncontradoException;
import com.sigoc.sigoc_web.fixtures.ObrasPrueba;
import com.sigoc.sigoc_web.domain.models.*;
import com.sigoc.sigoc_web.domain.ports.out.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import java.time.*;
import java.util.*;
import java.math.BigDecimal;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;
class ConsultaEnlacePagableTest {
    final Clock clock=Clock.fixed(Instant.parse("2026-11-30T12:00:00Z"),ZoneOffset.UTC);
    final ComprobantePort comps=mock(ComprobantePort.class);
    final ValorizacionPort vals=mock(ValorizacionPort.class);
    final ObrasPrueba obras=mock(ObrasPrueba.class);
    final PagoPort pagos=mock(PagoPort.class);
    final ConsultaEnlacePagable consulta=new ConsultaEnlacePagable(comps, vals,PuentesObrasPrueba.lectura(obras), clock, new IntentosPago(pagos, clock, 72));
    Comprobante c;Valorizacion v;Obra o;
    @BeforeEach void datos(){
        c=new Comprobante();c.setIdComprobante(1);c.setCodigoPago("codigo");c.setIdValorizacion(2);c.setActivo(true);c.setEstado("EMITIDO");c.setVenceEl(LocalDateTime.now(clock).plusHours(72));
        v=new Valorizacion();v.setIdValorizacion(2);v.setIdObra(3);v.setActivo(true);v.setEstado("FACTURADA");
        o=new Obra(3,"Obra","Cliente","Lima",BigDecimal.TEN,LocalDate.of(2026,1,1),LocalDate.of(2027,1,1),"En Ejecución",true,null);
        when(comps.findByCodigoPago("codigo")).thenReturn(Optional.of(c));when(comps.findByIdParaActualizar(1)).thenReturn(Optional.of(c));
        when(vals.findById(2)).thenReturn(Optional.of(v));when(vals.findByIdParaActualizar(2)).thenReturn(Optional.of(v));
        when(obras.findById(3)).thenReturn(Optional.of(o));when(pagos.findFechasRechazosDesde(any(),any())).thenReturn(List.of());
    }
    @ParameterizedTest @ValueSource(booleans={false,true}) void lecturaYBloqueoConservanElMismoContexto(boolean bloquear){
        var r=consulta.validar(" codigo ",bloquear);assertSame(c,r.comprobante());assertSame(v,r.valorizacion());assertEquals(PuentesObrasPrueba.vista(o),r.obra());
        verify(comps,bloquear?times(1):never()).findByIdParaActualizar(1);
        verify(vals,bloquear?times(1):never()).findByIdParaActualizar(2);
    }
    @ParameterizedTest @ValueSource(strings={"vencido","pagado","inactivo","obraCerrada","valPagada","valInactiva"})
    void estadosNoPagablesSeRechazan(String caso){
        switch(caso){
            case "vencido" -> c.setVenceEl(LocalDateTime.now(clock).minusSeconds(1));
            case "pagado" -> c.setEstado("PAGADO");case "inactivo" -> c.setActivo(false);
            case "obraCerrada" -> o.setEstado("Finalizada");case "valPagada" -> v.setEstado("PAGADA");
            case "valInactiva" -> v.setActivo(false);
        }
        assertThrows(RuntimeException.class,()->consulta.validar("codigo",true));
    }
    @Test void codigoVacioNoConsultaRepositorios(){
        assertThrows(com.sigoc.sigoc_web.shared.kernel.exceptions.RecursoNoEncontradoException.class,()->consulta.validar(" ",false));
        verify(comps,never()).findByCodigoPago(any());
    }
}
