package com.sigoc.sigoc_web.modules.identidad.domain.ports.in;

import com.sigoc.sigoc_web.shared.kernel.OperacionSoloLectura;

import com.sigoc.sigoc_web.modules.identidad.domain.models.Rol;
import com.sigoc.sigoc_web.modules.identidad.domain.models.Usuario;
import com.sigoc.sigoc_web.domain.models.UsuarioSesion;

import java.util.List;

/**
 * CU-23: Administración de usuarios y catálogo de roles (exclusivo de ADMIN).
 */
public interface GestionarUsuarioUseCase {
    @OperacionSoloLectura
    List<Rol> listarRoles();

    @OperacionSoloLectura
    List<Usuario> listar(UsuarioSesion actor);

    Usuario crear(UsuarioSesion actor, String nombreCompleto, String username, String clave, Integer idRol);

    void actualizar(UsuarioSesion actor, Integer idUsuario, String nombreCompleto, Integer idRol);

    void cambiarEstado(UsuarioSesion actor, Integer idUsuario, boolean activo);
}
