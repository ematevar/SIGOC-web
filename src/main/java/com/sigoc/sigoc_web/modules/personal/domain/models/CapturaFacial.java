package com.sigoc.sigoc_web.modules.personal.domain.models;

import java.util.Arrays;
import java.util.Objects;

/** Fotograma JPEG tomado para un paso del reto. Solo vive en memoria durante la petición. */
public record CapturaFacial(PasoVida paso, byte[] imagen) {

    @Override
    public boolean equals(Object otro) {
        return this == otro || otro instanceof CapturaFacial(PasoVida otroPaso, byte[] otraImagen)
                && paso == otroPaso && Arrays.equals(imagen, otraImagen);
    }

    @Override
    public int hashCode() {
        return 31 * Objects.hashCode(paso) + Arrays.hashCode(imagen);
    }

    /** No vuelca los bytes de la imagen en logs. */
    @Override
    public String toString() {
        return "CapturaFacial[paso=" + paso + ", bytes=" + (imagen == null ? 0 : imagen.length) + "]";
    }
}
