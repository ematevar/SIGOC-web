package com.sigoc.sigoc_web.support.notificaciones.infrastructure;

import com.sigoc.sigoc_web.domain.models.UsuarioSesion;
import com.sigoc.sigoc_web.support.notificaciones.api.AvisosOperativosUseCase;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** Envío inmediato de las alertas operativas vigentes. */
@RestController
@RequestMapping("/api/notificaciones/alertas")
public class AlertasController {

    private final AvisosOperativosUseCase avisos;

    public AlertasController(AvisosOperativosUseCase avisos) {
        this.avisos = avisos;
    }

    @PostMapping
    public Map<String, Integer> enviar(UsuarioSesion actor) {
        return Map.of("encolados", avisos.emitirAhora(actor));
    }
}
