package com.sigoc.sigoc_web.shared.kernel.exceptions;

/**
 * Marcación facial rechazada después de auditarse: la transacción se confirma para conservar el evento.
 */
public class MarcacionFacialRechazadaException extends ReglaNegocioException {
    public MarcacionFacialRechazadaException(String mensaje) {
        super(mensaje);
    }
}
