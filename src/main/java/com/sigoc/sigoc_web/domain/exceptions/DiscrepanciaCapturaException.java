package com.sigoc.sigoc_web.domain.exceptions;
/** Requiere conciliacion supervisada; nunca habilita una recaptura. */
public class DiscrepanciaCapturaException extends ReglaNegocioException {
    public DiscrepanciaCapturaException(String mensaje){super(mensaje);}
}
