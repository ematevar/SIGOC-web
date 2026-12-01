package com.sigoc.sigoc_web.fixtures;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.TransaccionPort;
import java.util.function.Supplier;
/** Solo pruebas unitarias: ejecuta en memoria, sin TX, rollback ni exclusion de BD. */
public final class TransaccionesSinBd implements TransaccionPort {
    // Doble unitario; no acredita suspension de una TX de BD.
    @Override public <T> T ejecutarSinTransaccion(java.util.function.Supplier<T> accion){return accion.get();}

    public <T> T ejecutarNueva(Supplier<T> accion){return accion.get();}
    public <T> T ejecutarNuevaSinRollbackPagoRechazado(Supplier<T> accion){return accion.get();}
}
