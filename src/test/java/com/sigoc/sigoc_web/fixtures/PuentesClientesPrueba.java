package com.sigoc.sigoc_web.fixtures;
import com.sigoc.sigoc_web.support.clientes.domain.ports.out.ClientePort;
import com.sigoc.sigoc_web.support.clientes.api.*;
/** Traduccion solo de fixtures: la produccion usa la API del propietario. */
public final class PuentesClientesPrueba {
    private PuentesClientesPrueba() {}
    public static ConsultaClientesApi consulta(ClientePort clientes){
        if(clientes==null)return null;
        return id->clientes.findById(id).map(c->new ClienteVista(c.getIdCliente(),c.getTipoDocumento(),c.getNumeroDocumento(),c.getNombreRazonSocial(),c.isActivo()));
    }
}
