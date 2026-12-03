package com.sigoc.sigoc_web.support.clientes.api;
import com.sigoc.sigoc_web.domain.models.UsuarioSesion;
import com.sigoc.sigoc_web.shared.kernel.OperacionSoloLectura;
import java.util.List;
public interface ClientesAdministracionApi {
    @OperacionSoloLectura List<ClienteAdministracion> listar(UsuarioSesion actor);
    ClienteAdministracion guardar(UsuarioSesion actor,Integer idCliente,String tipoDocumento,String numeroDocumento,String nombreRazonSocial,String telefono,String correo,String direccion);
    void eliminar(UsuarioSesion actor,Integer idCliente);
}
