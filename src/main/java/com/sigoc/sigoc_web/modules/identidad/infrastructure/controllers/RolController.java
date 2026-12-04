package com.sigoc.sigoc_web.modules.identidad.infrastructure.controllers;

import com.sigoc.sigoc_web.modules.identidad.domain.models.Rol;
import com.sigoc.sigoc_web.modules.identidad.domain.ports.in.GestionarUsuarioUseCase;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * CU-23: Consulta del catálogo de roles del sistema.
 */
@RestController
@RequestMapping("/api/roles")
public class RolController {

    private final GestionarUsuarioUseCase gestionarUsuario;

    public RolController(GestionarUsuarioUseCase gestionarUsuario) {
        this.gestionarUsuario = gestionarUsuario;
    }

    @GetMapping
    public List<Rol> listar(com.sigoc.sigoc_web.domain.models.UsuarioSesion actor) {
        com.sigoc.sigoc_web.support.autorizacion.api.PoliticaAcceso.verificar(actor,
                com.sigoc.sigoc_web.support.autorizacion.api.PoliticaAcceso.Permiso.GESTIONAR_USUARIOS);
        return gestionarUsuario.listarRoles();
    }
}
