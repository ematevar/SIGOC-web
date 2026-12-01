package com.sigoc.sigoc_web.modules.cobranza.domain.ports.out;

import java.util.function.Supplier;

/**
 * Puerto de salida para demarcar transacciones cortas independientes en flujos
 * que invocan llamadas HTTP externas (evita retener locks pesimistas durante I/O).
 */
public interface TransaccionPort {

    <T> T ejecutarNueva(Supplier<T> accion);

    <T> T ejecutarNuevaSinRollbackPagoRechazado(Supplier<T> accion);

    /** Suspende la TX del llamador durante I/O externo y la restaura al regresar. */
    <T> T ejecutarSinTransaccion(java.util.function.Supplier<T> accion);
}
