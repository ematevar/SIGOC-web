package com.sigoc.sigoc_web.modules.abastecimiento.domain.models;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public class CompraMaterial {
    @lombok.Getter @lombok.Setter
    private Integer idCompra;
    @lombok.Getter @lombok.Setter
    private Integer idProveedor;
    @lombok.Getter @lombok.Setter
    private String tipoComprobante;
    @lombok.Getter @lombok.Setter
    private LocalDate fechaCompra;
    @lombok.Getter @lombok.Setter
    private String numeroComprobante;
    @lombok.Getter @lombok.Setter
    private BigDecimal total;
    @lombok.Getter @lombok.Setter
    private boolean activo;
    @lombok.Getter @lombok.Setter
    private LocalDateTime fechaBorrado;

    public CompraMaterial() {
    }

    public CompraMaterial(Integer idCompra, Integer idProveedor, String tipoComprobante, LocalDate fechaCompra, String numeroComprobante, BigDecimal total, boolean activo, LocalDateTime fechaBorrado) {
        this.idCompra = idCompra;
        this.idProveedor = idProveedor;
        this.tipoComprobante = tipoComprobante;
        this.fechaCompra = fechaCompra;
        this.numeroComprobante = numeroComprobante;
        this.total = total;
        this.activo = activo;
        this.fechaBorrado = fechaBorrado;
    }

}
