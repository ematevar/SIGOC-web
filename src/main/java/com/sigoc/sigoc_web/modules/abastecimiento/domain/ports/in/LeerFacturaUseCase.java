package com.sigoc.sigoc_web.modules.abastecimiento.domain.ports.in;

import com.sigoc.sigoc_web.domain.models.UsuarioSesion;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Convierte la foto o el PDF de una factura en una PROPUESTA de compra.
 * No registra nada: una persona la revisa y la compra sigue su flujo normal.
 */
public interface LeerFacturaUseCase {

    Propuesta leer(UsuarioSesion actor, byte[] documento);

    record Propuesta(
            Integer idProveedor,
            String rucEmisor,
            String razonSocialEmisor,
            String tipoComprobante,
            String numeroComprobante,
            LocalDate fechaCompra,
            String moneda,
            BigDecimal total,
            String verificacionQr,
            List<Item> items,
            List<String> advertencias
    ) {
    }

    /** idMaterial es una sugerencia por parecido de nombre; null si no hay una clara. */
    record Item(String descripcion, String unidad, Integer idMaterial, BigDecimal cantidad, BigDecimal precioUnitario) {
    }
}
