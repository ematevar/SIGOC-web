package com.sigoc.inteligencia.domain.exception;

/** La IA no está configurada o no responde. SIGOC debe ofrecer el llenado manual. */
public class LectorNoDisponibleException extends RuntimeException {
    public LectorNoDisponibleException(String mensaje) {
        super(mensaje);
    }

    public LectorNoDisponibleException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }
}
