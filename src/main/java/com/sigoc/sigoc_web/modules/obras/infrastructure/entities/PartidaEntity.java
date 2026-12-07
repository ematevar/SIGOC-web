package com.sigoc.sigoc_web.modules.obras.infrastructure.entities;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.LocalDate;

@Entity
@Table(name = "partida")
public class PartidaEntity extends EntidadAuditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_partida")
    @lombok.Getter @lombok.Setter
    private Integer idPartida;
    @Column(name = "critica", nullable = false)
    @lombok.Getter @lombok.Setter
    private boolean critica;

    @Column(name = "id_obra", nullable = false)
    @lombok.Getter @lombok.Setter
    private Integer idObra;

    @Column(name = "nombre", nullable = false, length = 150)
    @lombok.Getter @lombok.Setter
    private String nombre;

    @Column(name = "unidad_medida", nullable = false, length = 20)
    @lombok.Getter @lombok.Setter
    private String unidadMedida;

    @Column(name = "metrado_planificado", nullable = false, precision = 10, scale = 2)
    @lombok.Getter @lombok.Setter
    private BigDecimal metradoPlanificado;

    @Column(name = "peso_presupuestal", nullable = false, precision = 5, scale = 2)
    @lombok.Getter @lombok.Setter
    private BigDecimal pesoPresupuestal;

    @Column(name = "fecha_inicio_plan")
    @lombok.Getter @lombok.Setter
    private LocalDate fechaInicioPlan;

    @Column(name = "fecha_fin_plan")
    @lombok.Getter @lombok.Setter
    private LocalDate fechaFinPlan;

    @Column(name = "activo", nullable = false)
    private boolean activo = true;

    @Column(name = "fecha_borrado")
    @lombok.Getter @lombok.Setter
    private LocalDateTime fechaBorrado;

    public PartidaEntity() {
    }

    public boolean isActivo() {
        return activo;
    }

    public void setActivo(boolean activo) {
        this.activo = activo;
    }

}
