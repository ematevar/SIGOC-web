package com.sigoc.inteligencia.infrastructure.web;

import com.sigoc.inteligencia.domain.model.FacturaLeida;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Forma pública del contrato v1. Se separa del modelo de dominio para que un cambio
 * interno no rompa a SIGOC. Si el contrato cambia, se crea /api/v2.
 */
public record LecturaFacturaResponse(
        String rucEmisor,
        String razonSocialEmisor,
        String tipoComprobante,
        String serieNumero,
        LocalDate fechaEmision,
        String moneda,
        List<Item> items,
        BigDecimal subtotal,
        BigDecimal igv,
        BigDecimal total,
        List<String> advertencias,
        String verificacionQr,
        boolean requiereRevision
) {
    public record Item(String descripcion, String unidad, BigDecimal cantidad, BigDecimal precioUnitario,
                       BigDecimal importe) {
    }

    static LecturaFacturaResponse de(FacturaLeida f) {
        return new LecturaFacturaResponse(
                f.rucEmisor(), f.razonSocialEmisor(), f.tipoComprobante(), f.serieNumero(), f.fechaEmision(),
                f.moneda(),
                f.items().stream()
                        .map(i -> new Item(i.descripcion(), i.unidad(), i.cantidad(), i.precioUnitario(), i.importe()))
                        .toList(),
                f.subtotal(), f.igv(), f.total(),
                f.advertencias(),
                f.verificacionQr().name(),
                true);
    }
}
