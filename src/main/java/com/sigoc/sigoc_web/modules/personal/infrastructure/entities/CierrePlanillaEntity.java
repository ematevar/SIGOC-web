package com.sigoc.sigoc_web.modules.personal.infrastructure.entities;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "cierre_planilla")
public class CierrePlanillaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_cierre")
    @lombok.Getter @lombok.Setter
    private Integer idCierre;

    @Column(name = "id_obra", nullable = false)
    @lombok.Getter @lombok.Setter
    private Integer idObra;

    @Column(name = "fecha_inicio_periodo", nullable = false)
    @lombok.Getter @lombok.Setter
    private LocalDate fechaInicioPeriodo;

    @Column(name = "fecha_fin_periodo", nullable = false)
    @lombok.Getter @lombok.Setter
    private LocalDate fechaFinPeriodo;

    @Column(name = "fecha_cierre", nullable = false)
    @lombok.Getter @lombok.Setter
    private LocalDateTime fechaCierre;

    @Column(name = "monto_total", nullable = false, precision = 12, scale = 2)
    @lombok.Getter @lombok.Setter
    private BigDecimal montoTotal;

    @Column(name = "id_usuario", nullable = false)
    @lombok.Getter @lombok.Setter
    private Integer idUsuario;

    @Column(name = "activo", nullable = false)
    private boolean activo = true;

    @Column(name = "fecha_borrado")
    @lombok.Getter @lombok.Setter
    private LocalDateTime fechaBorrado;

    public CierrePlanillaEntity() {
    }

    public boolean isActivo() { return activo; }
    public void setActivo(boolean activo) { this.activo = activo; }

}
