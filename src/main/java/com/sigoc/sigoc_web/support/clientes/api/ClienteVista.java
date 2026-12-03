package com.sigoc.sigoc_web.support.clientes.api;
/** Datos vigentes necesarios por Obras y Cobranza, sin exponer el modelo editable. */
public record ClienteVista(Integer idCliente,String tipoDocumento,String numeroDocumento,String nombreRazonSocial,boolean activo) {
    public Integer getIdCliente(){return idCliente;}
    public String getTipoDocumento(){return tipoDocumento;}
    public String getNumeroDocumento(){return numeroDocumento;}
    public String getNombreRazonSocial(){return nombreRazonSocial;}
    public boolean isActivo(){return activo;}
}
