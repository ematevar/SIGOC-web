package com.sigoc.sigoc_web.domain.ports.out;

import com.sigoc.sigoc_web.domain.models.Usuario;
import java.util.Optional;

/** Lectura de identidad habilitada para autenticar y revalidar una sesion. */
public interface ConsultaUsuarioSesionPort {
    Optional<Usuario> findHabilitadoByLogin(String login);
}
