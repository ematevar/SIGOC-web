package com.sigoc.sigoc_web.modules.abastecimiento.domain.models;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Lo que el lector de IA transcribió de un comprobante. Cualquier dato puede venir vacío. */
public record LecturaFactura(
        String rucEmisor,
        String razonSocialEmisor,
        String tipoComprobante,
        String serieNumero,
        LocalDate fechaEmision,
        String moneda,
        List<Linea> items,
        BigDecimal subtotal,
        BigDecimal igv,
        BigDecimal total,
        List<String> advertencias,
        String verificacionQr
) {
    public record Linea(String descripcion, String unidad, BigDecimal cantidad, BigDecimal precioUnitario) {
    }

    public LecturaFactura {
        items = items == null ? List.of() : List.copyOf(items);
        advertencias = advertencias == null ? List.of() : List.copyOf(advertencias);
    }
}
