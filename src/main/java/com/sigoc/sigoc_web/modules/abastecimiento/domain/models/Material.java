package com.sigoc.sigoc_web.modules.abastecimiento.domain.models;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public class Material {
    @lombok.Getter @lombok.Setter
    private Integer idMaterial;
    @lombok.Getter @lombok.Setter
    private String nombre;
    @lombok.Getter @lombok.Setter
    private String unidadMedida;
    @lombok.Getter @lombok.Setter
    private BigDecimal stockActual;
    @lombok.Getter @lombok.Setter
    private BigDecimal stockMinimo;
    @lombok.Getter @lombok.Setter
    private BigDecimal costoUnitarioRef;

    @lombok.Getter @lombok.Setter
    private boolean activo;
    @lombok.Getter @lombok.Setter
    private LocalDateTime fechaBorrado;

    public Material() {
    }

    public Material(Integer idMaterial, String nombre, String unidadMedida, BigDecimal stockActual, BigDecimal stockMinimo, BigDecimal costoUnitarioRef, boolean activo, LocalDateTime fechaBorrado) {
        this.idMaterial = idMaterial;
        this.nombre = nombre;
        this.unidadMedida = unidadMedida;
        this.stockActual = stockActual;
        this.stockMinimo = stockMinimo;
        this.costoUnitarioRef = costoUnitarioRef;
        this.activo = activo;
        this.fechaBorrado = fechaBorrado;
    }

    /**
     * RF-06 / RF-08: indica si el stock actual alcanzó o cayó por debajo del mínimo configurado.
     */
    public boolean isStockEnAlerta() {
        return stockActual != null && stockMinimo != null && stockActual.compareTo(stockMinimo) <= 0;
    }
}
