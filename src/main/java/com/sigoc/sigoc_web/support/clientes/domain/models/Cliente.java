package com.sigoc.sigoc_web.support.clientes.domain.models;

import java.time.LocalDateTime;

public class Cliente {
    @lombok.Getter @lombok.Setter
    private Integer idCliente;
    @lombok.Getter @lombok.Setter
    private String tipoDocumento;
    @lombok.Getter @lombok.Setter
    private String numeroDocumento;
    @lombok.Getter @lombok.Setter
    private String nombreRazonSocial;
    @lombok.Getter @lombok.Setter
    private String telefono;
    @lombok.Getter @lombok.Setter
    private String correo;
    @lombok.Getter @lombok.Setter
    private String direccion;
    @lombok.Getter @lombok.Setter
    private boolean activo;
    @lombok.Getter @lombok.Setter
    private LocalDateTime fechaBorrado;

    public Cliente() {
    }

    public Cliente(Integer idCliente, String tipoDocumento, String numeroDocumento, String nombreRazonSocial,
                   String telefono, String correo, String direccion, boolean activo, LocalDateTime fechaBorrado) {
        this.idCliente = idCliente;
        this.tipoDocumento = tipoDocumento;
        this.numeroDocumento = numeroDocumento;
        this.nombreRazonSocial = nombreRazonSocial;
        this.telefono = telefono;
        this.correo = correo;
        this.direccion = direccion;
        this.activo = activo;
        this.fechaBorrado = fechaBorrado;
    }

}
