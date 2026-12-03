package com.sigoc.sigoc_web.modules.personal.domain.models;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public class CierrePlanilla {
    @lombok.Getter @lombok.Setter
    private Integer idCierre;
    @lombok.Getter @lombok.Setter
    private Integer idObra;
    @lombok.Getter @lombok.Setter
    private LocalDate fechaInicioPeriodo;
    @lombok.Getter @lombok.Setter
    private LocalDate fechaFinPeriodo;
    @lombok.Getter @lombok.Setter
    private LocalDateTime fechaCierre;
    @lombok.Getter @lombok.Setter
    private BigDecimal montoTotal;
    @lombok.Getter @lombok.Setter
    private Integer idUsuario;
    @lombok.Getter @lombok.Setter
    private boolean activo;
    @lombok.Getter @lombok.Setter
    private LocalDateTime fechaBorrado;

    public CierrePlanilla() {
    }

    public CierrePlanilla(Integer idCierre, Integer idObra, LocalDate fechaInicioPeriodo, LocalDate fechaFinPeriodo, LocalDateTime fechaCierre, BigDecimal montoTotal, Integer idUsuario, boolean activo, LocalDateTime fechaBorrado) {
        this.idCierre = idCierre;
        this.idObra = idObra;
        this.fechaInicioPeriodo = fechaInicioPeriodo;
        this.fechaFinPeriodo = fechaFinPeriodo;
        this.fechaCierre = fechaCierre;
        this.montoTotal = montoTotal;
        this.idUsuario = idUsuario;
        this.activo = activo;
        this.fechaBorrado = fechaBorrado;
    }

}
