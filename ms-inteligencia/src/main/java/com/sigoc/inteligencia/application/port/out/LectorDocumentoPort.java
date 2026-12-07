package com.sigoc.inteligencia.application.port.out;

import com.sigoc.inteligencia.domain.model.Documento;
import com.sigoc.inteligencia.domain.model.FacturaLeida;

/**
 * Puerto de salida hacia el motor que lee la imagen (hoy Gemini).
 * Cambiar de proveedor de IA solo exige otro adaptador; el resto del servicio no cambia.
 */
public interface LectorDocumentoPort {

    boolean disponible();

    /** Devuelve los datos tal como se leyeron, sin advertencias. */
    FacturaLeida leerFactura(Documento documento);
}
