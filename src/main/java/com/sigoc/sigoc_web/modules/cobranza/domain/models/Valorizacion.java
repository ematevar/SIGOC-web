package com.sigoc.sigoc_web.modules.cobranza.domain.models;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public class Valorizacion {
    @lombok.Getter @lombok.Setter
    private Integer idValorizacion;
    @lombok.Getter @lombok.Setter
    private Integer idObra;
    private Integer numero = 1;
    @lombok.Getter @lombok.Setter
    private String periodo;
    @lombok.Getter @lombok.Setter
    private LocalDate periodoInicio;
    @lombok.Getter @lombok.Setter
    private LocalDate periodoFin;
    @lombok.Getter @lombok.Setter
    private LocalDate fechaEmision;
    private BigDecimal avanceAcumulado = BigDecimal.ZERO;
    @lombok.Getter @lombok.Setter
    private BigDecimal porcentajeAvancePeriodo;
    private BigDecimal subtotal = BigDecimal.ZERO;
    private BigDecimal igv = BigDecimal.ZERO;
    private BigDecimal total = BigDecimal.ZERO;
    @lombok.Getter @lombok.Setter
    private BigDecimal montoValorizado;
    @lombok.Getter @lombok.Setter
    private String estado;
    @lombok.Getter @lombok.Setter
    private boolean activo;
    @lombok.Getter @lombok.Setter
    private LocalDateTime fechaBorrado;

    public Valorizacion() {
    }

    public Valorizacion(Integer idValorizacion, Integer idObra, String periodo, LocalDate fechaEmision,
                        BigDecimal porcentajeAvancePeriodo, BigDecimal montoValorizado, String estado,
                        boolean activo, LocalDateTime fechaBorrado) {
        this(idValorizacion, idObra, 1, periodo, null, null, fechaEmision, BigDecimal.ZERO,
                porcentajeAvancePeriodo, BigDecimal.ZERO, BigDecimal.ZERO, montoValorizado,
                montoValorizado, estado, activo, fechaBorrado);
    }

    public Valorizacion(Integer idValorizacion, Integer idObra, Integer numero, String periodo,
                        LocalDate periodoInicio, LocalDate periodoFin, LocalDate fechaEmision,
                        BigDecimal avanceAcumulado, BigDecimal porcentajeAvancePeriodo,
                        BigDecimal subtotal, BigDecimal igv, BigDecimal total,
                        BigDecimal montoValorizado, String estado, boolean activo, LocalDateTime fechaBorrado) {
        this.idValorizacion = idValorizacion;
        this.idObra = idObra;
        this.numero = numero != null ? numero : 1;
        this.periodo = periodo;
        this.periodoInicio = periodoInicio;
        this.periodoFin = periodoFin;
        this.fechaEmision = fechaEmision;
        this.avanceAcumulado = avanceAcumulado;
        this.porcentajeAvancePeriodo = porcentajeAvancePeriodo;
        this.subtotal = subtotal;
        this.igv = igv;
        this.total = total;
        this.montoValorizado = montoValorizado;
        this.estado = estado;
        this.activo = activo;
        this.fechaBorrado = fechaBorrado;
    }

    public boolean estaPagada() {
        return "PAGADA".equalsIgnoreCase(estado);
    }

    public boolean puedeFacturarse() {
        return activo && "PENDIENTE".equalsIgnoreCase(estado);
    }

    public Integer getNumero() { return numero; }
    public void setNumero(Integer numero) { this.numero = numero; }

    public BigDecimal getAvanceAcumulado() { return avanceAcumulado; }
    public void setAvanceAcumulado(BigDecimal avanceAcumulado) { this.avanceAcumulado = avanceAcumulado; }

    public BigDecimal getSubtotal() { return subtotal; }
    public void setSubtotal(BigDecimal subtotal) { this.subtotal = subtotal; }
    public BigDecimal getIgv() { return igv; }
    public void setIgv(BigDecimal igv) { this.igv = igv; }
    public BigDecimal getTotal() { return total; }
    public void setTotal(BigDecimal total) { this.total = total; }

}
