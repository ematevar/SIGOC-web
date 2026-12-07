package com.sigoc.sigoc_web.modules.finanzas.domain.models;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public class Egreso {
    @lombok.Getter @lombok.Setter
    private Integer idEgreso;
    @lombok.Getter @lombok.Setter
    private Integer idObra;
    @lombok.Getter @lombok.Setter
    private Integer idPartida;
    @lombok.Getter @lombok.Setter
    private LocalDate fecha;
    @lombok.Getter @lombok.Setter
    private String tipoEgreso;
    @lombok.Getter @lombok.Setter
    private String concepto;
    @lombok.Getter @lombok.Setter
    private BigDecimal monto;
    @lombok.Getter @lombok.Setter
    private Integer idCompra;
    @lombok.Getter @lombok.Setter
    private Integer idCierre;
    @lombok.Getter @lombok.Setter
    private boolean activo;
    @lombok.Getter @lombok.Setter
    private LocalDateTime fechaBorrado;

    public Egreso() {
    }
    public Egreso(Integer idEgreso, Integer idObra, LocalDate fecha, String tipoEgreso, String concepto, BigDecimal monto, Integer idCompra, Integer idCierre, boolean activo, LocalDateTime fechaBorrado) {
        this.idEgreso = idEgreso;
        this.idObra = idObra;
        this.fecha = fecha;
        this.tipoEgreso = tipoEgreso;
        this.concepto = concepto;
        this.monto = monto;
        this.idCompra = idCompra;
        this.idCierre = idCierre;
        this.activo = activo;
        this.fechaBorrado = fechaBorrado;
    }

}
