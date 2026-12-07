package com.sigoc.sigoc_web.modules.obras.infrastructure.entities;
import com.sigoc.sigoc_web.support.auditoria.api.Auditable;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "avance_partida")
@EntityListeners(AuditoriaEntityListener.class)
public class AvancePartidaEntity implements Auditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_avance")
    @lombok.Getter @lombok.Setter
    private Integer idAvance;

    @Column(name = "id_partida", nullable = false)
    @lombok.Getter @lombok.Setter
    private Integer idPartida;
    @Column(name = "metrado_ejecutado", precision = 14, scale = 4)
    @lombok.Getter @lombok.Setter
    private BigDecimal metradoEjecutado;

    @Column(name = "fecha_reporte", nullable = false)
    @lombok.Getter @lombok.Setter
    private LocalDate fechaReporte;

    @Column(name = "porcentaje_avance", nullable = false, precision = 5, scale = 2)
    @lombok.Getter @lombok.Setter
    private BigDecimal porcentajeAvance;

    @Column(name = "observaciones", length = 255)
    @lombok.Getter @lombok.Setter
    private String observaciones;

    @Column(name = "id_usuario", nullable = false)
    @lombok.Getter @lombok.Setter
    private Integer idUsuario;

    @Column(name = "activo", nullable = false)
    private boolean activo = true;

    @Column(name = "fecha_borrado")
    @lombok.Getter @lombok.Setter
    private LocalDateTime fechaBorrado;

    @Column(name = "fecha_registro")
    @lombok.Getter @lombok.Setter
    private LocalDateTime fechaRegistro;

    public AvancePartidaEntity() {
    }

    public boolean isActivo() {
        return activo;
    }

    public void setActivo(boolean activo) {
        this.activo = activo;
    }

}
