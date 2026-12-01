package com.sigoc.sigoc_web.application.usecases;
import com.sigoc.sigoc_web.modules.cobranza.application.usecases.ConsolidacionPago;
import com.sigoc.sigoc_web.modules.cobranza.application.usecases.ConsultaEnlacePagable;
import com.sigoc.sigoc_web.modules.cobranza.application.usecases.IntentosPago;
import com.sigoc.sigoc_web.modules.cobranza.application.usecases.ProcesarPagoExterno;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.TransaccionPort;
import com.sigoc.sigoc_web.fixtures.PuentesObrasPrueba;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class TransaccionObligatoriaTest {
    @Test void constructorRechazaAusenciaDeTransacciones(){
        var e=assertThrows(NullPointerException.class,()->new ProcesarPagoExterno(null,PuentesObrasPrueba.lectura(null), null, null, null, null, null, java.time.Clock.systemUTC(), null, new ConsultaEnlacePagable(null, null,PuentesObrasPrueba.lectura(null), java.time.Clock.systemUTC(), new IntentosPago(null, java.time.Clock.systemUTC(), 72)), new IntentosPago(null, java.time.Clock.systemUTC(), 72), new ConsolidacionPago(null, null, null, null, java.time.Clock.systemUTC())));
        assertEquals("TransaccionPort es obligatorio",e.getMessage());
    }
}
