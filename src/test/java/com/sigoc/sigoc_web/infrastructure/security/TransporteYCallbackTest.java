package com.sigoc.sigoc_web.infrastructure.security;

import com.sigoc.sigoc_web.modules.identidad.infrastructure.security.TransporteSeguroFilter;
import com.sigoc.sigoc_web.modules.cobranza.infrastructure.controllers.PublicPagoController;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.in.*;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class TransporteYCallbackTest {
    @Test void perfilSeguroRechazaHttpAunqueElClienteDeclareForwardedHttps() throws Exception {
        var filtro=new TransporteSeguroFilter(true);
        var req=new MockHttpServletRequest("POST","/api/public/pagos/token/simulada");
        req.addHeader("X-Forwarded-Proto","https");
        var res=new MockHttpServletResponse();var chain=new MockFilterChain();
        filtro.doFilter(req,res,chain);
        assertEquals(403,res.getStatus());assertNull(chain.getRequest());
    }
    @Test void httpsYDesarrolloLocalConservanSuRutaDeEjecucion() throws Exception {
        for(boolean seguro:new boolean[]{true,false}) {
            var req=new MockHttpServletRequest("POST","/api/auth/login");req.setSecure(seguro);
            var res=new MockHttpServletResponse();var chain=new MockFilterChain();
            new TransporteSeguroFilter(seguro).doFilter(req,res,chain);
            assertNotNull(chain.getRequest());assertEquals(200,res.getStatus());
        }
    }
    @Test void callbackSoloUsaElOrigenConfigurado() {
        var pagos=mock(ProcesarPagoExternoUseCase.class);
        var c=new PublicPagoController(mock(GestionarCobranzaUseCase.class),pagos,
                mock(ProcesarPagoTarjetaUseCase.class),mock(GestionarComprobanteUseCase.class),
                "https://sigoc.example",true);
        c.crearOrdenPayPal("token");
        verify(pagos).crearOrdenPublica("token","https://sigoc.example/pago/token?paypalResultado=ok",
                "https://sigoc.example/pago/token?paypalResultado=cancelado");
        assertThrows(IllegalArgumentException.class,()->new PublicPagoController(null,null,null,null,"http://sigoc.example",true));
        assertThrows(IllegalArgumentException.class,()->new PublicPagoController(null,null,null,null,"https://usuario@sigoc.example",true));
    }
    @Test void ordenExternaExcesivaOMalformadaSeRechazaAntesDeProcesar() {
        try(var factory=Validation.buildDefaultValidatorFactory()) {
            var v=factory.getValidator();
            for(String id:new String[]{"X".repeat(65),"../otra","orden con espacios",""})
                assertFalse(v.validate(new PublicPagoController.CapturaPayPalRequest(id)).isEmpty(),id);
            assertTrue(v.validate(new PublicPagoController.CapturaPayPalRequest("ORDEN-123")).isEmpty());
        }
    }
}
