package com.sigoc.sigoc_web.domain.services;
import com.sigoc.sigoc_web.modules.cobranza.domain.services.CotizacionCobro;
import com.sigoc.sigoc_web.modules.cobranza.domain.models.TipoCambio;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.TipoCambioPort;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import java.math.BigDecimal;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class CotizacionCobroTest {
    @Test void ausenciaDePuertoOCotizacionConservaFallback(){
        assertEquals(new BigDecimal("3.7500"),CotizacionCobro.valor(null));
        var p=mock(TipoCambioPort.class);when(p.findByPar("USD","PEN")).thenReturn(Optional.empty());
        assertEquals(new BigDecimal("3.7500"),CotizacionCobro.valor(p));
    }
    @ParameterizedTest @ValueSource(strings={"0","-1"}) void noPositivoConservaFallback(String valor){
        var p=mock(TipoCambioPort.class);when(p.findByPar("USD","PEN")).thenReturn(Optional.of(new TipoCambio(1,"USD","PEN",new BigDecimal(valor),null,null)));
        assertEquals(new BigDecimal("3.7500"),CotizacionCobro.valor(p));
    }
    @Test void cotizacionManualYConversionConservanEscalas(){
        var p=mock(TipoCambioPort.class);when(p.findByPar("USD","PEN")).thenReturn(Optional.of(new TipoCambio(1,"USD","PEN",new BigDecimal("3.9500"),null,null)));
        assertEquals(new BigDecimal("3.9500"),CotizacionCobro.valor(p));
        assertEquals(new BigDecimal("31.47"),CotizacionCobro.aUsd(new BigDecimal("118.00"),CotizacionCobro.POR_DEFECTO));
    }
}
