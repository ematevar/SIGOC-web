package com.sigoc.sigoc_web.application.usecases;

import com.sigoc.sigoc_web.modules.cobranza.application.usecases.*;
import com.sigoc.sigoc_web.modules.cobranza.domain.models.*;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.*;
import com.sigoc.sigoc_web.modules.obras.api.*;
import com.sigoc.sigoc_web.support.auditoria.api.AuditoriaEventoPort;
import com.sigoc.sigoc_web.shared.kernel.exceptions.*;
import com.sigoc.sigoc_web.fixtures.TransaccionesSinBd;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import java.math.BigDecimal;
import java.time.Clock;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class CapturaLegacySeguraTest {
    @ParameterizedTest @ValueSource(strings={"DESCONOCIDO","EXCEPCION","DISCREPANCIA"})
    void incertidumbreODiscrepanciaNoReabrenElComprobante(String caso){
        var comp=new Comprobante();comp.setIdComprobante(1);comp.setSerieNumero("CV01-1");comp.setTotal(new BigDecimal("118"));comp.setEstado("EMITIDO");
        var val=new Valorizacion();val.setIdValorizacion(2);
        var obra=mock(ObraVista.class);when(obra.getIdObra()).thenReturn(3);
        var enlaces=mock(ConsultaEnlacePagable.class);
        when(enlaces.validar(eq("enlace"),anyBoolean())).thenReturn(new ConsultaEnlacePagable.ContextoEnlace(comp,val,obra));
        var provider=mock(PasarelaPagoExternaPort.class);when(provider.nombreProveedor()).thenReturn("PAYPAL_SANDBOX");
        if(caso.equals("EXCEPCION"))when(provider.capturarOrden("ORD-1")).thenThrow(new IllegalStateException("Red sintética"));
        else when(provider.capturarOrden("ORD-1")).thenReturn(caso.equals("DESCONOCIDO")
                ?PasarelaPagoExternaPort.ResultadoCaptura.desconocido("Sin confirmación")
                :new PasarelaPagoExternaPort.ResultadoCaptura(true,"CAP-1",new BigDecimal("32"),"USD","COMPLETED"));
        var pagos=mock(PagoPort.class);var consolidacion=mock(ConsolidacionPago.class);var audit=mock(AuditoriaEventoPort.class);
        var compPort=mock(ComprobantePort.class);when(compPort.findByIdParaActualizar(1)).thenReturn(java.util.Optional.of(comp));
        var vals=mock(ValorizacionPort.class);when(vals.findByIdParaActualizar(2)).thenReturn(java.util.Optional.of(val));
        var obras=mock(ConsultaObrasApi.class);when(obras.findById(3)).thenReturn(java.util.Optional.of(obra));
        var servicio=new ProcesarPagoExterno(pagos,obras,vals,compPort,mock(TipoCambioPort.class),provider,
                new TransaccionesSinBd(),Clock.systemUTC(),audit,enlaces,mock(IntentosPago.class),consolidacion);
        if(caso.equals("DISCREPANCIA"))assertThrows(PagoRechazadoException.class,()->servicio.capturarPublico("enlace","ORD-1"));
        else assertThrows(ReglaNegocioException.class,()->servicio.capturarPublico("enlace","ORD-1"));
        assertEquals("PENDIENTE_CAPTURA",comp.getEstado());
        verifyNoInteractions(consolidacion);verify(pagos,never()).guardar(any());verify(audit).registrar(any());
    }
}
