package com.sigoc.sigoc_web.modules.abastecimiento.infrastructure.entities;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "detalle_compra")
public class DetalleCompraEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_detalle")
    @lombok.Getter @lombok.Setter
    private Integer idDetalle;

    @Column(name = "id_compra", nullable = false)
    @lombok.Getter @lombok.Setter
    private Integer idCompra;

    @Column(name = "id_material", nullable = false)
    @lombok.Getter @lombok.Setter
    private Integer idMaterial;

    @Column(name = "cantidad", nullable = false, precision = 10, scale = 2)
    @lombok.Getter @lombok.Setter
    private BigDecimal cantidad;

    @Column(name = "precio_unitario", nullable = false, precision = 10, scale = 2)
    @lombok.Getter @lombok.Setter
    private BigDecimal precioUnitario;

    @Column(name = "subtotal", nullable = false, precision = 12, scale = 2)
    @lombok.Getter @lombok.Setter
    private BigDecimal subtotal;

    @Column(name = "activo", nullable = false)
    private boolean activo = true;

    @Column(name = "fecha_borrado")
    @lombok.Getter @lombok.Setter
    private LocalDateTime fechaBorrado;

    public DetalleCompraEntity() {
    }

    public boolean isActivo() { return activo; }
    public void setActivo(boolean activo) { this.activo = activo; }

}
