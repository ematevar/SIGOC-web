package com.sigoc.sigoc_web.modules.personal.domain.models;

import com.sigoc.sigoc_web.modules.personal.api.EstadosAsistencia;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

public class Asistencia {
    @lombok.Getter @lombok.Setter
    private Integer idAsistencia;
    @lombok.Getter @lombok.Setter
    private Integer idEmpleado;
    @lombok.Getter @lombok.Setter
    private Integer idObra;
    @lombok.Getter @lombok.Setter
    private LocalDate fecha;
    @lombok.Getter @lombok.Setter
    private LocalTime horaEntrada;
    @lombok.Getter @lombok.Setter
    private LocalTime horaSalida;
    @lombok.Getter @lombok.Setter
    private String estado;
    @lombok.Getter @lombok.Setter
    private boolean activo;
    @lombok.Getter @lombok.Setter
    private LocalDateTime fechaBorrado;
    @lombok.Getter @lombok.Setter
    private MetodoMarcacion metodoEntrada = MetodoMarcacion.MANUAL;
    /** Null mientras no exista hora de salida. */
    @lombok.Getter @lombok.Setter
    private MetodoMarcacion metodoSalida;
    @lombok.Getter @lombok.Setter
    private BigDecimal confianzaEntrada;
    @lombok.Getter @lombok.Setter
    private BigDecimal confianzaSalida;

    public Asistencia() {
    }

    public Asistencia(Integer idAsistencia, Integer idEmpleado, Integer idObra, LocalDate fecha, LocalTime horaEntrada, LocalTime horaSalida, String estado, boolean activo, LocalDateTime fechaBorrado) {
        this.idAsistencia = idAsistencia;
        this.idEmpleado = idEmpleado;
        this.idObra = idObra;
        this.fecha = fecha;
        this.horaEntrada = horaEntrada;
        this.horaSalida = horaSalida;
        this.estado = estado;
        this.activo = activo;
        this.fechaBorrado = fechaBorrado;
        this.metodoSalida = horaSalida != null ? MetodoMarcacion.MANUAL : null;
    }

    /**
     * Indica si la asistencia habilita producción (RF-12) y es remunerada en planilla (RF-14).
     */
    public boolean esAsistenciaValida() {
        return EstadosAsistencia.esValida(estado);
    }
}
