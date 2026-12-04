package com.sigoc.sigoc_web.modules.personal.domain.models;

/** Fotograma JPEG tomado para un paso del reto. Solo vive en memoria durante la petición. */
public record CapturaFacial(PasoVida paso, byte[] imagen) {
}
