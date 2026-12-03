package com.sigoc.sigoc_web.modules.obras.api.spi;
/** Capacidad de lectura de Obras; integracion conserva el SQL cruzado actual. */
public interface ConsultaDependenciasObra {
    boolean tieneMovimientos(Integer idObra);
}
