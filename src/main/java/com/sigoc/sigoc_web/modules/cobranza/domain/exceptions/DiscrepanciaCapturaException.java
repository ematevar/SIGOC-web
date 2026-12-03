package com.sigoc.sigoc_web.modules.cobranza.domain.exceptions;
import com.sigoc.sigoc_web.shared.kernel.exceptions.ReglaNegocioException;
/** Requiere conciliacion supervisada; nunca habilita una recaptura. */
public class DiscrepanciaCapturaException extends ReglaNegocioException {
    public DiscrepanciaCapturaException(String mensaje){super(mensaje);}
}
