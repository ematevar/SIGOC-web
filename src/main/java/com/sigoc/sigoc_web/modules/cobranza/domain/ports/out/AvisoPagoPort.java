package com.sigoc.sigoc_web.modules.cobranza.domain.ports.out;

/** Informa que un cobro quedó registrado. Es de mejor esfuerzo: nunca debe afectar al pago. */
public interface AvisoPagoPort {
    void pagoRegistrado(Integer idPago, String nombreObra);
}
