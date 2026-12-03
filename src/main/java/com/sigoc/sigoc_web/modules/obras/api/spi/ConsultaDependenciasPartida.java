package com.sigoc.sigoc_web.modules.obras.api.spi;
/** Capacidad de lectura de Obras; integracion conserva el SQL cruzado actual. */
public interface ConsultaDependenciasPartida {
    boolean tieneMovimientos(Integer idPartida);
}
