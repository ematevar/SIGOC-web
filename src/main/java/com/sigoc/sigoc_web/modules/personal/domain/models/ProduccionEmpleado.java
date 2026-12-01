package com.sigoc.sigoc_web.modules.personal.domain.models;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public class ProduccionEmpleado {
    @lombok.Getter @lombok.Setter
    private Integer idProduccion;
    @lombok.Getter @lombok.Setter
    private Integer idEmpleado;
    @lombok.Getter @lombok.Setter
    private Integer idPartida;
    @lombok.Getter @lombok.Setter
    private LocalDate fecha;
    @lombok.Getter @lombok.Setter
    private BigDecimal cantidadProducida;
    @lombok.Getter @lombok.Setter
    private boolean activo;
    @lombok.Getter @lombok.Setter
    private LocalDateTime fechaBorrado;

    public ProduccionEmpleado() {
    }
    public ProduccionEmpleado(Integer idProduccion, Integer idEmpleado, Integer idPartida, LocalDate fecha, BigDecimal cantidadProducida, boolean activo, LocalDateTime fechaBorrado) {
        this.idProduccion = idProduccion;
        this.idEmpleado = idEmpleado;
        this.idPartida = idPartida;
        this.fecha = fecha;
        this.cantidadProducida = cantidadProducida;
        this.activo = activo;
        this.fechaBorrado = fechaBorrado;
    }

}
