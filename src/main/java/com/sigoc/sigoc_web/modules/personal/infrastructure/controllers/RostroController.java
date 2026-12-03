package com.sigoc.sigoc_web.modules.personal.infrastructure.controllers;

import com.sigoc.sigoc_web.domain.models.UsuarioSesion;
import com.sigoc.sigoc_web.modules.personal.domain.ports.in.EnrolarRostroUseCase;
import com.sigoc.sigoc_web.modules.personal.infrastructure.controllers.dto.BiometriaDtos.CapturaRequest;
import com.sigoc.sigoc_web.modules.personal.infrastructure.controllers.dto.BiometriaDtos.EnrolarRostroRequest;
import com.sigoc.sigoc_web.modules.personal.infrastructure.controllers.dto.BiometriaDtos.EstadoRostroResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Enrolamiento facial de trabajadores. */
@RestController
@RequestMapping("/api/empleados")
public class RostroController {

    private final EnrolarRostroUseCase enrolarRostro;

    public RostroController(EnrolarRostroUseCase enrolarRostro) {
        this.enrolarRostro = enrolarRostro;
    }

    @GetMapping("/rostros")
    public List<EstadoRostroResponse> estado(UsuarioSesion actor) {
        return enrolarRostro.estadoEnrolamiento(actor).stream().map(EstadoRostroResponse::de).toList();
    }

    @PostMapping("/{id}/rostro")
    @ResponseStatus(HttpStatus.CREATED)
    public EstadoRostroResponse enrolar(UsuarioSesion actor, @PathVariable Integer id,
                                        @Valid @RequestBody EnrolarRostroRequest body) {
        return EstadoRostroResponse.de(enrolarRostro.enrolar(actor, id, body.consentimiento(),
                body.capturas().stream().map(CapturaRequest::aDominio).toList()));
    }

    @DeleteMapping("/{id}/rostro")
    public ResponseEntity<Void> revocar(UsuarioSesion actor, @PathVariable Integer id) {
        enrolarRostro.revocar(actor, id);
        return ResponseEntity.noContent().build();
    }
}
