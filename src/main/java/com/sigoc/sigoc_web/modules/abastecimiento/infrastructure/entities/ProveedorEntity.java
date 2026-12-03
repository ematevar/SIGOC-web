package com.sigoc.sigoc_web.modules.abastecimiento.infrastructure.entities;

import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "proveedor")
public class ProveedorEntity extends EntidadAuditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_proveedor")
    @lombok.Getter @lombok.Setter
    private Integer idProveedor;

    @Column(name = "razon_social", nullable = false, length = 150)
    @lombok.Getter @lombok.Setter
    private String razonSocial;

    @Column(name = "ruc", nullable = false, length = 11, unique = true)
    @lombok.Getter @lombok.Setter
    private String ruc;

    @Column(name = "telefono", length = 20)
    @lombok.Getter @lombok.Setter
    private String telefono;

    @Column(name = "direccion", length = 200)
    @lombok.Getter @lombok.Setter
    private String direccion;

    @Column(name = "activo", nullable = false)
    private boolean activo = true;

    @Column(name = "fecha_borrado")
    @lombok.Getter @lombok.Setter
    private LocalDateTime fechaBorrado;

    public ProveedorEntity() {
    }

    public boolean isActivo() {
        return activo;
    }

    public void setActivo(boolean activo) {
        this.activo = activo;
    }

}
