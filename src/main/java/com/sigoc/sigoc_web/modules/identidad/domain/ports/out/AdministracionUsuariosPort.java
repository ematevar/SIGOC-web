package com.sigoc.sigoc_web.modules.identidad.domain.ports.out;

import com.sigoc.sigoc_web.modules.identidad.domain.models.Usuario;
import java.util.Optional;
import java.util.List;

/** Administracion de usuarios; no concede acceso a escritura de credenciales. */
public interface AdministracionUsuariosPort {
    List<Usuario> findAll();
    Optional<Usuario> findById(Integer idUsuario);
    boolean existsByLogin(String login);
    /** Serializa cambios que pueden retirar al ultimo administrador; participa en la TX del llamador. */
    void bloquearAdministracion();
    long contarAdminsActivos();
    Usuario crear(Usuario usuario);
    void actualizarDatos(Integer idUsuario, String nombreCompleto, Integer idRol);
    void cambiarEstado(Integer idUsuario, boolean activo);
}
