package com.sigoc.sigoc_web.support.clientes.infrastructure.entities;

import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "cliente")
public class ClienteEntity extends EntidadAuditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_cliente")
    @lombok.Getter @lombok.Setter
    private Integer idCliente;

    @Column(name = "tipo_documento", nullable = false, length = 10)
    @lombok.Getter @lombok.Setter
    private String tipoDocumento;

    @Column(name = "numero_documento", nullable = false, unique = true, length = 11)
    @lombok.Getter @lombok.Setter
    private String numeroDocumento;

    @Column(name = "nombre_razon_social", nullable = false, length = 150)
    @lombok.Getter @lombok.Setter
    private String nombreRazonSocial;

    @Column(name = "telefono", nullable = false, length = 15)
    @lombok.Getter @lombok.Setter
    private String telefono;

    @Column(name = "correo", length = 120)
    @lombok.Getter @lombok.Setter
    private String correo;

    @Column(name = "direccion", length = 200)
    @lombok.Getter @lombok.Setter
    private String direccion;

    @Column(name = "activo", nullable = false)
    private boolean activo = true;

    @Column(name = "fecha_borrado")
    @lombok.Getter @lombok.Setter
    private LocalDateTime fechaBorrado;

    public ClienteEntity() {
    }

    public boolean isActivo() { return activo; }
    public void setActivo(boolean activo) { this.activo = activo; }

}
