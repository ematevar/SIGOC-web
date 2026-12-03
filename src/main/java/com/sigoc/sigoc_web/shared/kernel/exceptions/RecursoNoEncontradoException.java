package com.sigoc.sigoc_web.shared.kernel.exceptions;

/**
 * Se lanza cuando el registro solicitado no existe.
 */
public class RecursoNoEncontradoException extends RuntimeException {
    public RecursoNoEncontradoException(String mensaje) {
        super(mensaje);
    }
}
