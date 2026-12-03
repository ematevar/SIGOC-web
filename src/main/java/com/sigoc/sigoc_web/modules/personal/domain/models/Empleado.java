package com.sigoc.sigoc_web.modules.personal.domain.models;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public class Empleado {
    @lombok.Getter @lombok.Setter
    private Integer idEmpleado;
    @lombok.Getter @lombok.Setter
    private String nombresApellidos;
    @lombok.Getter @lombok.Setter
    private String dni;
    @lombok.Getter @lombok.Setter
    private String cargo;
    @lombok.Getter @lombok.Setter
    private BigDecimal jornalDiario;
    @lombok.Getter @lombok.Setter
    private LocalDate fechaIngreso;

    @lombok.Getter @lombok.Setter
    private boolean activo;
    @lombok.Getter @lombok.Setter
    private LocalDateTime fechaBorrado;

    public Empleado() {
    }

    public Empleado(Integer idEmpleado, String nombresApellidos, String dni, String cargo, BigDecimal jornalDiario, LocalDate fechaIngreso, boolean activo, LocalDateTime fechaBorrado) {
        this.idEmpleado = idEmpleado;
        this.nombresApellidos = nombresApellidos;
        this.dni = dni;
        this.cargo = cargo;
        this.jornalDiario = jornalDiario;
        this.fechaIngreso = fechaIngreso;
        this.activo = activo;
        this.fechaBorrado = fechaBorrado;
    }

}
