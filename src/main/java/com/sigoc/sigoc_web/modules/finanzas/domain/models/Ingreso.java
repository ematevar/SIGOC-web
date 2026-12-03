package com.sigoc.sigoc_web.modules.finanzas.domain.models;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public class Ingreso {
    @lombok.Getter @lombok.Setter
    private Integer idIngreso;
    @lombok.Getter @lombok.Setter
    private Integer idObra;
    @lombok.Getter @lombok.Setter
    private Integer idPago;
    @lombok.Getter @lombok.Setter
    private LocalDate fecha;
    @lombok.Getter @lombok.Setter
    private String concepto;
    @lombok.Getter @lombok.Setter
    private BigDecimal monto;
    @lombok.Getter @lombok.Setter
    private boolean activo;
    @lombok.Getter @lombok.Setter
    private LocalDateTime fechaBorrado;

    public Ingreso() {
    }

    public Ingreso(Integer idIngreso, Integer idObra, LocalDate fecha, String concepto,
                   BigDecimal monto, boolean activo, LocalDateTime fechaBorrado) {
        this(idIngreso, idObra, null, fecha, concepto, monto, activo, fechaBorrado);
    }

    public Ingreso(Integer idIngreso, Integer idObra, Integer idPago, LocalDate fecha, String concepto,
                   BigDecimal monto, boolean activo, LocalDateTime fechaBorrado) {
        this.idIngreso = idIngreso;
        this.idObra = idObra;
        this.idPago = idPago;
        this.fecha = fecha;
        this.concepto = concepto;
        this.monto = monto;
        this.activo = activo;
        this.fechaBorrado = fechaBorrado;
    }

}
