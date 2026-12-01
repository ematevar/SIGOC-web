package com.sigoc.sigoc_web.modules.cobranza.domain.models;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public class Comprobante {
    @lombok.Getter @lombok.Setter
    private Integer idComprobante;
    @lombok.Getter @lombok.Setter
    private Integer idValorizacion;
    @lombok.Getter @lombok.Setter
    private String tipoComprobante;
    private String serie = "CV01";
    private Integer numero = 1;
    @lombok.Getter @lombok.Setter
    private String serieNumero;
    @lombok.Getter @lombok.Setter
    private LocalDate fechaEmision;
    @lombok.Getter @lombok.Setter
    private BigDecimal subtotal;
    @lombok.Getter @lombok.Setter
    private BigDecimal igv;
    @lombok.Getter @lombok.Setter
    private BigDecimal total;
    @lombok.Getter @lombok.Setter
    private String codigoPago;
    @lombok.Getter @lombok.Setter
    private LocalDateTime venceEl;
    @lombok.Getter @lombok.Setter
    private String estado;
    @lombok.Getter @lombok.Setter
    private boolean activo;
    @lombok.Getter @lombok.Setter
    private LocalDateTime fechaBorrado;

    public Comprobante() {
    }

    public Comprobante(Integer idComprobante, Integer idValorizacion, String tipoComprobante, String serieNumero,
                       LocalDate fechaEmision, BigDecimal subtotal, BigDecimal igv, BigDecimal total,
                       String estado, boolean activo, LocalDateTime fechaBorrado) {
        this(idComprobante, idValorizacion, tipoComprobante, "CV01", 1, serieNumero,
                fechaEmision, subtotal, igv, total, null, null, estado, activo, fechaBorrado);
    }

    public Comprobante(Integer idComprobante, Integer idValorizacion, String tipoComprobante, String serie,
                       Integer numero, String serieNumero, LocalDate fechaEmision, BigDecimal subtotal,
                       BigDecimal igv, BigDecimal total, String codigoPago, LocalDateTime venceEl,
                       String estado, boolean activo, LocalDateTime fechaBorrado) {
        this.idComprobante = idComprobante;
        this.idValorizacion = idValorizacion;
        this.tipoComprobante = tipoComprobante;
        this.serie = serie != null ? serie : "CV01";
        this.numero = numero != null ? numero : 1;
        this.serieNumero = serieNumero;
        this.fechaEmision = fechaEmision;
        this.subtotal = subtotal;
        this.igv = igv;
        this.total = total;
        this.codigoPago = codigoPago;
        this.venceEl = venceEl;
        this.estado = estado;
        this.activo = activo;
        this.fechaBorrado = fechaBorrado;
    }

    public boolean esPagable() {
        return activo && "EMITIDO".equalsIgnoreCase(estado);
    }

    public boolean esEnlaceVigente(LocalDateTime ahora) {
        return codigoPago != null && !codigoPago.isBlank()
                && (venceEl == null || !ahora.isAfter(venceEl));
    }

    public String getSerie() { return serie; }
    public void setSerie(String serie) { this.serie = serie; }
    public Integer getNumero() { return numero; }
    public void setNumero(Integer numero) { this.numero = numero; }

}
