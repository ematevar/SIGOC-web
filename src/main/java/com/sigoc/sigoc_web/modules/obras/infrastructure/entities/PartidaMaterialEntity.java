package com.sigoc.sigoc_web.modules.obras.infrastructure.entities;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "partida_material")
public class PartidaMaterialEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_partida_material")
    @lombok.Getter @lombok.Setter
    private Integer idPartidaMaterial;

    @Column(name = "id_partida", nullable = false)
    @lombok.Getter @lombok.Setter
    private Integer idPartida;

    @Column(name = "id_material", nullable = false)
    @lombok.Getter @lombok.Setter
    private Integer idMaterial;

    @Column(name = "cantidad_presupuestada", nullable = false, precision = 10, scale = 2)
    @lombok.Getter @lombok.Setter
    private BigDecimal cantidadPresupuestada;

    @Column(name = "activo", nullable = false)
    private boolean activo = true;

    @Column(name = "fecha_borrado")
    @lombok.Getter @lombok.Setter
    private LocalDateTime fechaBorrado;

    public PartidaMaterialEntity() {
    }

    public boolean isActivo() {
        return activo;
    }

    public void setActivo(boolean activo) {
        this.activo = activo;
    }

}
