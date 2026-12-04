package com.sigoc.sigoc_web.application.usecases;
import com.sigoc.sigoc_web.modules.cobranza.application.usecases.ConsolidacionPago;
import com.sigoc.sigoc_web.modules.cobranza.application.usecases.ConsultaEnlacePagable;
import com.sigoc.sigoc_web.modules.cobranza.application.usecases.IntentosPago;
import com.sigoc.sigoc_web.modules.cobranza.application.usecases.ProcesarPagoExterno;
import com.sigoc.sigoc_web.fixtures.PuentesObrasPrueba;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class TransaccionObligatoriaTest {
    @Test void constructorRechazaAusenciaDeTransacciones(){
        var e=assertThrows(NullPointerException.class,()->new ProcesarPagoExterno(null,null,null,null,null,null,null,null,null,true));
        assertEquals("TransaccionPort es obligatorio",e.getMessage());
    }
}
