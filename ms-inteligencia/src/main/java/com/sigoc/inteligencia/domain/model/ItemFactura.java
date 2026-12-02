package com.sigoc.inteligencia.domain.model;

import java.math.BigDecimal;

/** Una línea del comprobante, tal como aparece impresa. */
public record ItemFactura(
        String descripcion,
        String unidad,
        BigDecimal cantidad,
        BigDecimal precioUnitario,
        BigDecimal importe
) {
}
