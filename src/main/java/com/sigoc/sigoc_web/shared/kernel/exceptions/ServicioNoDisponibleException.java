package com.sigoc.sigoc_web.shared.kernel.exceptions;

/**
 * Se lanza cuando una capacidad opcional (p. ej. el motor biométrico) no puede atender la solicitud (HTTP 503).
 */
public class ServicioNoDisponibleException extends RuntimeException {
    public ServicioNoDisponibleException(String mensaje) {
        super(mensaje);
    }

    public ServicioNoDisponibleException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }
}
