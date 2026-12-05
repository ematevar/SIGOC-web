package com.sigoc.inteligencia.domain.exception;

/** La IA respondió, pero no se pudo obtener un comprobante legible de la imagen. */
public class LecturaFallidaException extends RuntimeException {
    public LecturaFallidaException(String mensaje) {
        super(mensaje);
    }

    public LecturaFallidaException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }
}
