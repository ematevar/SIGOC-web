package com.sigoc.sigoc_web.modules.abastecimiento.infrastructure.entities;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "compra_material")
public class CompraMaterialEntity extends EntidadAuditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_compra")
    @lombok.Getter @lombok.Setter
    private Integer idCompra;

    @Column(name = "id_proveedor", nullable = false)
    @lombok.Getter @lombok.Setter
    private Integer idProveedor;

    @Column(name = "tipo_comprobante", nullable = false, length = 20)
    @lombok.Getter @lombok.Setter
    private String tipoComprobante;

    @Column(name = "fecha_compra", nullable = false)
    @lombok.Getter @lombok.Setter
    private LocalDate fechaCompra;

    @Column(name = "numero_comprobante", nullable = false, length = 30)
    @lombok.Getter @lombok.Setter
    private String numeroComprobante;

    @Column(name = "total", nullable = false, precision = 12, scale = 2)
    @lombok.Getter @lombok.Setter
    private BigDecimal total;

    @Column(name = "activo", nullable = false)
    private boolean activo = true;

    @Column(name = "fecha_borrado")
    @lombok.Getter @lombok.Setter
    private LocalDateTime fechaBorrado;

    public CompraMaterialEntity() {
    }

    public boolean isActivo() { return activo; }
    public void setActivo(boolean activo) { this.activo = activo; }

}
