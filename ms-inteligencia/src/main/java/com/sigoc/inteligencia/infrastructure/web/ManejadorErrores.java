package com.sigoc.inteligencia.infrastructure.web;

import com.sigoc.inteligencia.domain.exception.DocumentoInvalidoException;
import com.sigoc.inteligencia.domain.exception.LectorNoDisponibleException;
import com.sigoc.inteligencia.domain.exception.LecturaFallidaException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;

/**
 * Traduce errores a un JSON estable {codigo, mensaje}. SIGOC decide qué hacer por el código:
 * LECTOR_NO_DISPONIBLE y LECTURA_FALLIDA llevan al llenado manual; nunca bloquean la compra.
 */
@RestControllerAdvice
public class ManejadorErrores {

    private static final Logger log = LoggerFactory.getLogger(ManejadorErrores.class);

    public record ErrorResponse(String codigo, String mensaje) {
    }

    @ExceptionHandler(DocumentoInvalidoException.class)
    ResponseEntity<ErrorResponse> documentoInvalido(DocumentoInvalidoException e) {
        return error(HttpStatus.BAD_REQUEST, "DOCUMENTO_INVALIDO", e.getMessage());
    }

    @ExceptionHandler({MissingServletRequestPartException.class, MultipartException.class})
    ResponseEntity<ErrorResponse> sinArchivo(Exception e) {
        if (e instanceof MaxUploadSizeExceededException) {
            return error(HttpStatus.CONTENT_TOO_LARGE, "DOCUMENTO_MUY_GRANDE", "El archivo supera el tamaño máximo de 8 MB.");
        }
        return error(HttpStatus.BAD_REQUEST, "DOCUMENTO_INVALIDO", "Adjunta la foto o el PDF en el campo 'archivo'.");
    }

    @ExceptionHandler(LectorNoDisponibleException.class)
    ResponseEntity<ErrorResponse> noDisponible(LectorNoDisponibleException e) {
        return error(HttpStatus.SERVICE_UNAVAILABLE, "LECTOR_NO_DISPONIBLE", e.getMessage());
    }

    @ExceptionHandler(LecturaFallidaException.class)
    ResponseEntity<ErrorResponse> lecturaFallida(LecturaFallidaException e) {
        return error(HttpStatus.UNPROCESSABLE_CONTENT, "LECTURA_FALLIDA", e.getMessage());
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ErrorResponse> inesperado(Exception e) {
        log.error("Error no controlado", e);
        return error(HttpStatus.INTERNAL_SERVER_ERROR, "ERROR_INTERNO", "Ocurrió un error inesperado en el servicio de IA.");
    }

    private static ResponseEntity<ErrorResponse> error(HttpStatus status, String codigo, String mensaje) {
        return ResponseEntity.status(status).body(new ErrorResponse(codigo, mensaje));
    }
}
