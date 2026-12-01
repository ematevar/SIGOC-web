package com.sigoc.sigoc_web.modules.personal.infrastructure.entities;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "empleado")
public class EmpleadoEntity extends EntidadAuditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_empleado")
    @lombok.Getter @lombok.Setter
    private Integer idEmpleado;

    @Column(name = "nombres_apellidos", nullable = false, length = 150)
    @lombok.Getter @lombok.Setter
    private String nombresApellidos;

    @Column(name = "dni", nullable = false, length = 8, unique = true)
    @lombok.Getter @lombok.Setter
    private String dni;

    @Column(name = "cargo", nullable = false, length = 60)
    @lombok.Getter @lombok.Setter
    private String cargo;

    @Column(name = "jornal_diario", nullable = false, precision = 8, scale = 2)
    @lombok.Getter @lombok.Setter
    private BigDecimal jornalDiario;

    @Column(name = "fecha_ingreso", nullable = false)
    @lombok.Getter @lombok.Setter
    private LocalDate fechaIngreso;

    @Column(name = "activo", nullable = false)
    private boolean activo = true;

    @Column(name = "fecha_borrado")
    @lombok.Getter @lombok.Setter
    private LocalDateTime fechaBorrado;

    public EmpleadoEntity() {
    }

    public boolean isActivo() { return activo; }
    public void setActivo(boolean activo) { this.activo = activo; }

}
