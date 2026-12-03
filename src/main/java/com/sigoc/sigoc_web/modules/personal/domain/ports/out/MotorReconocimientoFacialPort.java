package com.sigoc.sigoc_web.modules.personal.domain.ports.out;

import com.sigoc.sigoc_web.modules.personal.domain.models.DeteccionRostro;

import java.util.Optional;

public interface MotorReconocimientoFacialPort {

    boolean disponible();

    /** Identificador del modelo que genera los embeddings; plantillas de otro modelo no son comparables. */
    String modelo();

    /** Vacío si la imagen no contiene exactamente un rostro utilizable. */
    Optional<DeteccionRostro> analizar(byte[] imagenJpeg);
}
