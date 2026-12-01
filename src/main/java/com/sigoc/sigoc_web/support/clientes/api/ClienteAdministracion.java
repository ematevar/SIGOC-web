package com.sigoc.sigoc_web.support.clientes.api;
/** Resultado de administracion; conserva los siete datos del contrato HTTP. */
public record ClienteAdministracion(Integer idCliente,String tipoDocumento,String numeroDocumento,String nombreRazonSocial,String telefono,String correo,String direccion) {
    public Integer getIdCliente(){return idCliente;}
    public String getTipoDocumento(){return tipoDocumento;}
    public String getNumeroDocumento(){return numeroDocumento;}
    public String getNombreRazonSocial(){return nombreRazonSocial;}
    public String getTelefono(){return telefono;}
    public String getCorreo(){return correo;}
    public String getDireccion(){return direccion;}
}
