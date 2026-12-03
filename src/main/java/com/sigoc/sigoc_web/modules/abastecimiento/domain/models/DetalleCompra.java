package com.sigoc.sigoc_web.modules.abastecimiento.domain.models;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class DetalleCompra {
    @lombok.Getter @lombok.Setter
    private Integer idDetalleCompra;
    @lombok.Getter @lombok.Setter
    private Integer idCompra;
    @lombok.Getter @lombok.Setter
    private Integer idMaterial;
    @lombok.Getter @lombok.Setter
    private BigDecimal cantidad;
    @lombok.Getter @lombok.Setter
    private BigDecimal precioUnitario;
    @lombok.Getter @lombok.Setter
    private BigDecimal subtotal;
    @lombok.Getter @lombok.Setter
    private boolean activo;
    @lombok.Getter @lombok.Setter
    private LocalDateTime fechaBorrado;

    public DetalleCompra() {
    }

    public DetalleCompra(Integer idDetalleCompra, Integer idCompra, Integer idMaterial, BigDecimal cantidad, BigDecimal precioUnitario, BigDecimal subtotal, boolean activo, LocalDateTime fechaBorrado) {
        this.idDetalleCompra = idDetalleCompra;
        this.idCompra = idCompra;
        this.idMaterial = idMaterial;
        this.cantidad = cantidad;
        this.precioUnitario = precioUnitario;
        this.subtotal = subtotal;
        this.activo = activo;
        this.fechaBorrado = fechaBorrado;
    }

}
