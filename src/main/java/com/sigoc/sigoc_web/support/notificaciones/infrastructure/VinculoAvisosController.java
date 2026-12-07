package com.sigoc.sigoc_web.support.notificaciones.infrastructure;

import com.sigoc.sigoc_web.domain.models.UsuarioSesion;
import com.sigoc.sigoc_web.support.notificaciones.api.VinculoAvisosUseCase;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** Avisos por Telegram de la cuenta autenticada. No recibe identificadores de usuario. */
@RestController
@RequestMapping("/api/notificaciones/vinculo")
public class VinculoAvisosController {

    private final VinculoAvisosUseCase avisos;

    public VinculoAvisosController(VinculoAvisosUseCase avisos) {
        this.avisos = avisos;
    }

    @GetMapping
    public VinculoAvisosUseCase.Estado estado(UsuarioSesion actor) {
        return avisos.estado(actor);
    }

    @PostMapping
    public VinculoAvisosUseCase.Enlace vincular(UsuarioSesion actor) {
        return avisos.vincular(actor);
    }

    @DeleteMapping
    public Map<String, Boolean> desvincular(UsuarioSesion actor) {
        avisos.desvincular(actor);
        return Map.of("vinculado", false);
    }

    @PostMapping("/prueba")
    public Map<String, Boolean> probar(UsuarioSesion actor) {
        return Map.of("enviado", avisos.enviarPrueba(actor));
    }
}
