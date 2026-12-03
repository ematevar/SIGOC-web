package com.sigoc.sigoc_web.modules.obras.domain.models;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class PartidaMaterial {
    @lombok.Getter @lombok.Setter
    private Integer idPartidaMaterial;
    @lombok.Getter @lombok.Setter
    private Integer idPartida;
    @lombok.Getter @lombok.Setter
    private Integer idMaterial;
    @lombok.Getter @lombok.Setter
    private BigDecimal cantidadPresupuestada;
    @lombok.Getter @lombok.Setter
    private boolean activo;
    @lombok.Getter @lombok.Setter
    private LocalDateTime fechaBorrado;

    public PartidaMaterial() {
    }
    public PartidaMaterial(Integer idPartidaMaterial, Integer idPartida, Integer idMaterial, BigDecimal cantidadPresupuestada, boolean activo, LocalDateTime fechaBorrado) {
        this.idPartidaMaterial = idPartidaMaterial;
        this.idPartida = idPartida;
        this.idMaterial = idMaterial;
        this.cantidadPresupuestada = cantidadPresupuestada;
        this.activo = activo;
        this.fechaBorrado = fechaBorrado;
    }

}
