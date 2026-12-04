package com.sigoc.sigoc_web.modules.personal.infrastructure.entities;

import com.sigoc.sigoc_web.modules.personal.domain.models.MetodoMarcacion;
import jakarta.persistence.*;
import org.hibernate.annotations.ColumnDefault;

import java.math.BigDecimal;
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

    @Enumerated(EnumType.STRING)
    @ColumnDefault("'MANUAL'")
    @Column(name = "metodo_entrada", nullable = false, length = 10, columnDefinition = "varchar(10)")
    @lombok.Getter @lombok.Setter
    private MetodoMarcacion metodoEntrada = MetodoMarcacion.MANUAL;

    @Enumerated(EnumType.STRING)
    @Column(name = "metodo_salida", length = 10, columnDefinition = "varchar(10)")
    @lombok.Getter @lombok.Setter
    private MetodoMarcacion metodoSalida;

    @Column(name = "confianza_entrada", precision = 5, scale = 4)
    @lombok.Getter @lombok.Setter
    private BigDecimal confianzaEntrada;

    @Column(name = "confianza_salida", precision = 5, scale = 4)
    @lombok.Getter @lombok.Setter
    private BigDecimal confianzaSalida;

    public AsistenciaEntity() {
    }

    public boolean isActivo() { return activo; }
    public void setActivo(boolean activo) { this.activo = activo; }

}
