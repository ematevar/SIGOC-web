package com.sigoc.sigoc_web.support.clientes.application;
import com.sigoc.sigoc_web.support.clientes.api.*;
import com.sigoc.sigoc_web.support.clientes.domain.ports.in.GestionarClienteUseCase;
import com.sigoc.sigoc_web.support.clientes.domain.models.Cliente;
import com.sigoc.sigoc_web.domain.models.UsuarioSesion;
import java.util.List;
/** Mantiene el proxy TX del caso de uso; solo traduce resultados a valores de API. */
public final class AdministracionClientes implements ClientesAdministracionApi {
    private final GestionarClienteUseCase administrar;
    public AdministracionClientes(GestionarClienteUseCase administrar){this.administrar=administrar;}
    private ClienteAdministracion vista(Cliente c){return new ClienteAdministracion(c.getIdCliente(),c.getTipoDocumento(),c.getNumeroDocumento(),c.getNombreRazonSocial(),c.getTelefono(),c.getCorreo(),c.getDireccion());}
    public List<ClienteAdministracion> listar(UsuarioSesion actor){return administrar.listar(actor).stream().map(this::vista).toList();}
    public ClienteAdministracion guardar(UsuarioSesion actor,Integer id,String tipo,String documento,String nombre,String telefono,String correo,String direccion){return vista(administrar.guardar(actor,id,tipo,documento,nombre,telefono,correo,direccion));}
    public void eliminar(UsuarioSesion actor,Integer id){administrar.eliminar(actor,id);}
}
