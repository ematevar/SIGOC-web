package com.sigoc.sigoc_web.modules.abastecimiento.domain.models;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public class ConsumoMaterial {
    @lombok.Getter @lombok.Setter
    private Integer idConsumo;
    @lombok.Getter @lombok.Setter
    private Integer idPartida;
    @lombok.Getter @lombok.Setter
    private Integer idMaterial;
    @lombok.Getter @lombok.Setter
    private LocalDate fechaConsumo;
    @lombok.Getter @lombok.Setter
    private BigDecimal cantidad;
    @lombok.Getter @lombok.Setter
    private Integer idUsuario;
    @lombok.Getter @lombok.Setter
    private boolean activo;
    @lombok.Getter @lombok.Setter
    private LocalDateTime fechaBorrado;

    public ConsumoMaterial() {
    }

    public ConsumoMaterial(Integer idConsumo, Integer idPartida, Integer idMaterial, LocalDate fechaConsumo, BigDecimal cantidad, Integer idUsuario, boolean activo, LocalDateTime fechaBorrado) {
        this.idConsumo = idConsumo;
        this.idPartida = idPartida;
        this.idMaterial = idMaterial;
        this.fechaConsumo = fechaConsumo;
        this.cantidad = cantidad;
        this.idUsuario = idUsuario;
        this.activo = activo;
        this.fechaBorrado = fechaBorrado;
    }

}
