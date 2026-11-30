package com.sigoc.sigoc_web.domain.ports.out;
/** Capacidad de lectura de Obras; integracion conserva el SQL cruzado actual. */
public interface ConsultaDependenciasPartida {
    boolean tieneMovimientos(Integer idPartida);
}
