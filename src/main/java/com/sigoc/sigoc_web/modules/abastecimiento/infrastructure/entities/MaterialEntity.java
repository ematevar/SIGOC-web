package com.sigoc.sigoc_web.modules.abastecimiento.infrastructure.entities;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "material")
public class MaterialEntity extends EntidadAuditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_material")
    @lombok.Getter @lombok.Setter
    private Integer idMaterial;

    @Column(name = "nombre", nullable = false, length = 120)
    @lombok.Getter @lombok.Setter
    private String nombre;

    @Column(name = "unidad_medida", nullable = false, length = 20)
    @lombok.Getter @lombok.Setter
    private String unidadMedida;

    @Column(name = "stock_actual", nullable = false, precision = 10, scale = 2)
    private BigDecimal stockActual = BigDecimal.ZERO;

    @Column(name = "stock_minimo", nullable = false, precision = 10, scale = 2)
    private BigDecimal stockMinimo = BigDecimal.ZERO;

    @Column(name = "costo_unitario_ref", nullable = false, precision = 10, scale = 2)
    private BigDecimal costoUnitarioRef = BigDecimal.ZERO;

    @Column(name = "activo", nullable = false)
    private boolean activo = true;

    @Column(name = "fecha_borrado")
    @lombok.Getter @lombok.Setter
    private LocalDateTime fechaBorrado;

    public MaterialEntity() {
    }

    public BigDecimal getStockActual() {
        return stockActual;
    }

    public void setStockActual(BigDecimal stockActual) {
        this.stockActual = stockActual;
    }

    public BigDecimal getStockMinimo() {
        return stockMinimo;
    }

    public void setStockMinimo(BigDecimal stockMinimo) {
        this.stockMinimo = stockMinimo;
    }

    public BigDecimal getCostoUnitarioRef() {
        return costoUnitarioRef;
    }

    public void setCostoUnitarioRef(BigDecimal costoUnitarioRef) {
        this.costoUnitarioRef = costoUnitarioRef;
    }

    public boolean isActivo() {
        return activo;
    }

    public void setActivo(boolean activo) {
        this.activo = activo;
    }

}
