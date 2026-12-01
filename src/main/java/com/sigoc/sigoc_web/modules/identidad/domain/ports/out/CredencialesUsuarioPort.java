package com.sigoc.sigoc_web.modules.identidad.domain.ports.out;

import com.sigoc.sigoc_web.modules.identidad.domain.models.Usuario;
import java.util.Optional;

/** Consulta de credencial vigente y sustitucion de hash del usuario identificado. */
public interface CredencialesUsuarioPort {
    Optional<Usuario> findById(Integer idUsuario);
    void actualizarClave(Integer idUsuario, String passwordHash);
}
