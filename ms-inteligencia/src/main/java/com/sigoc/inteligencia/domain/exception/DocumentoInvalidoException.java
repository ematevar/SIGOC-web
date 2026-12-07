package com.sigoc.inteligencia.domain.exception;

/** El archivo enviado no se puede procesar (vacío, muy grande o de otro formato). */
public class DocumentoInvalidoException extends RuntimeException {
    public DocumentoInvalidoException(String mensaje) {
        super(mensaje);
    }
}
