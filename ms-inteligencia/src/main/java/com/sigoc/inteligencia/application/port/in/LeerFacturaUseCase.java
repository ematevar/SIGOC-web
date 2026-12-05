package com.sigoc.inteligencia.application.port.in;

import com.sigoc.inteligencia.domain.model.FacturaLeida;

/** Puerto de entrada: leer un comprobante a partir de su foto o PDF. */
public interface LeerFacturaUseCase {

    FacturaLeida leer(byte[] archivo);

    boolean lectorDisponible();
}
