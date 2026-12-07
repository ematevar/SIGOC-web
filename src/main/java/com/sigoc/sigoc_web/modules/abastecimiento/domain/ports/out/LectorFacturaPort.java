package com.sigoc.sigoc_web.modules.abastecimiento.domain.ports.out;

import com.sigoc.sigoc_web.modules.abastecimiento.domain.models.LecturaFactura;

/** Lector externo de comprobantes. No guarda nada ni conoce datos de SIGOC. */
public interface LectorFacturaPort {

    LecturaFactura leer(byte[] documento, String tipoMime);
}
