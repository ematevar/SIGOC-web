package com.sigoc.inteligencia.domain.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Datos que la IA pudo leer de un comprobante. Es una PROPUESTA: cualquier campo
 * puede venir vacío (null) y SIGOC siempre la hace revisar por una persona.
 * Este servicio no conoce proveedores ni materiales de SIGOC; solo devuelve texto y números.
 */
public record FacturaLeida(
        String rucEmisor,
        String razonSocialEmisor,
        String tipoComprobante,
        String serieNumero,
        LocalDate fechaEmision,
        String moneda,
        List<ItemFactura> items,
        BigDecimal subtotal,
        BigDecimal igv,
        BigDecimal total,
        List<String> advertencias
) {
    public FacturaLeida {
        items = items == null ? List.of() : List.copyOf(items);
        advertencias = advertencias == null ? List.of() : List.copyOf(advertencias);
    }

    public FacturaLeida conAdvertencias(List<String> nuevas) {
        return new FacturaLeida(rucEmisor, razonSocialEmisor, tipoComprobante, serieNumero, fechaEmision,
                moneda, items, subtotal, igv, total, nuevas);
    }
}
