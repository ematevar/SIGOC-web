package com.sigoc.sigoc_web.modules.personal.infrastructure.entities;

import jakarta.persistence.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

@Entity
@Table(name = "asistencia")
public class AsistenciaEntity extends EntidadAuditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_asistencia")
    @lombok.Getter @lombok.Setter
    private Integer idAsistencia;

    @Column(name = "id_empleado", nullable = false)
    @lombok.Getter @lombok.Setter
    private Integer idEmpleado;

    @Column(name = "id_obra", nullable = false)
    @lombok.Getter @lombok.Setter
    private Integer idObra;

    @Column(name = "fecha", nullable = false)
    @lombok.Getter @lombok.Setter
    private LocalDate fecha;

    @Column(name = "hora_entrada")
    @lombok.Getter @lombok.Setter
    private LocalTime horaEntrada;

    @Column(name = "hora_salida")
    @lombok.Getter @lombok.Setter
    private LocalTime horaSalida;

    @Column(name = "estado", nullable = false, length = 15)
    @lombok.Getter @lombok.Setter
    private String estado;

    @Column(name = "activo", nullable = false)
    private boolean activo = true;

    @Column(name = "fecha_borrado")
    @lombok.Getter @lombok.Setter
    private LocalDateTime fechaBorrado;

    public AsistenciaEntity() {
    }

    public boolean isActivo() { return activo; }
    public void setActivo(boolean activo) { this.activo = activo; }

}
