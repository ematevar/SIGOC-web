package com.sigoc.inteligencia.application.port.out;

import com.sigoc.inteligencia.domain.model.Documento;

import java.util.Optional;

/**
 * Puerto de salida hacia el lector de códigos QR (hoy ZXing, sin internet ni IA).
 * Devuelve el texto crudo del QR; interpretarlo es tarea del dominio.
 */
public interface LectorQrPort {

    /** Texto del QR, o vacío si no hay uno legible. Nunca lanza excepciones por una imagen rara. */
    Optional<String> leerTexto(Documento documento);
}
