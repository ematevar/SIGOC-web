package com.sigoc.sigoc_web.support.clientes.application;
import com.sigoc.sigoc_web.support.clientes.api.*;
import com.sigoc.sigoc_web.support.clientes.domain.ports.out.ClientePort;
import java.util.Optional;
/** Proyecta la lectura del propietario; el llamador conserva sus limites TX. */
public final class ConsultaClientes implements ConsultaClientesApi {
    private final ClientePort clientes;
    public ConsultaClientes(ClientePort clientes){this.clientes=clientes;}
    public Optional<ClienteVista> findById(Integer idCliente){
        return clientes.findById(idCliente).map(c->new ClienteVista(c.getIdCliente(),c.getTipoDocumento(),c.getNumeroDocumento(),c.getNombreRazonSocial(),c.isActivo()));
    }
}
