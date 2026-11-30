package com.sigoc.sigoc_web.application.usecases;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class TransaccionObligatoriaTest {
    @Test void constructorRechazaAusenciaDeTransacciones(){
        var e=assertThrows(NullPointerException.class,()->new ProcesarPagoExterno(null,null,null,null,null,null,null,null,java.time.Clock.systemUTC(),72,null, new ConsultaEnlacePagable(null, null, null, null, java.time.Clock.systemUTC(), 72, new IntentosPago(null, java.time.Clock.systemUTC(), 72)), new IntentosPago(null, java.time.Clock.systemUTC(), 72)));
        assertEquals("TransaccionPort es obligatorio",e.getMessage());
    }
}
