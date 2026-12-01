package com.sigoc.sigoc_web.modules.abastecimiento.domain.models;

public class Proveedor {
    @lombok.Getter @lombok.Setter
    private Integer idProveedor;
    @lombok.Getter @lombok.Setter
    private String razonSocial;
    @lombok.Getter @lombok.Setter
    private String ruc;
    @lombok.Getter @lombok.Setter
    private String telefono;
    @lombok.Getter @lombok.Setter
    private String direccion;
    @lombok.Getter @lombok.Setter
    private boolean activo;

    public Proveedor() {
    }

    public Proveedor(Integer idProveedor, String razonSocial, String ruc, String telefono, String direccion, boolean activo) {
        this.idProveedor = idProveedor;
        this.razonSocial = razonSocial;
        this.ruc = ruc;
        this.telefono = telefono;
        this.direccion = direccion;
        this.activo = activo;
    }

}
