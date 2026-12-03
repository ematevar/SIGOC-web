package com.sigoc.sigoc_web.modules.personal.infrastructure.controllers;

import com.sigoc.sigoc_web.domain.models.UsuarioSesion;
import com.sigoc.sigoc_web.modules.personal.domain.ports.in.MarcarAsistenciaFacialUseCase;
import com.sigoc.sigoc_web.modules.personal.infrastructure.controllers.dto.BiometriaDtos.CapturaRequest;
import com.sigoc.sigoc_web.modules.personal.infrastructure.controllers.dto.BiometriaDtos.MarcacionFacialResponse;
import com.sigoc.sigoc_web.modules.personal.infrastructure.controllers.dto.BiometriaDtos.MarcarAsistenciaFacialRequest;
import com.sigoc.sigoc_web.modules.personal.infrastructure.controllers.dto.BiometriaDtos.RetoResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/** Marcación de asistencia por reconocimiento facial con prueba de vida. */
@RestController
@RequestMapping("/api/asistencias/facial")
public class AsistenciaFacialController {

    private final MarcarAsistenciaFacialUseCase marcarAsistencia;

    public AsistenciaFacialController(MarcarAsistenciaFacialUseCase marcarAsistencia) {
        this.marcarAsistencia = marcarAsistencia;
    }

    @PostMapping("/retos")
    @ResponseStatus(HttpStatus.CREATED)
    public RetoResponse emitirReto(UsuarioSesion actor) {
        return RetoResponse.de(marcarAsistencia.emitirReto(actor));
    }

    /** 201 cuando se marcó; 200 cuando la coincidencia es dudosa o rechazada y no se creó nada. */
    @PostMapping
    public ResponseEntity<MarcacionFacialResponse> marcar(UsuarioSesion actor,
                                                          @Valid @RequestBody MarcarAsistenciaFacialRequest body) {
        var resultado = marcarAsistencia.marcar(actor, body.idReto(), body.idObra(), body.tipo(),
                body.capturas().stream().map(CapturaRequest::aDominio).toList(), body.idEmpleadoConfirmado());
        return ResponseEntity.status(resultado.asistencia() != null ? HttpStatus.CREATED : HttpStatus.OK)
                .body(MarcacionFacialResponse.de(resultado));
    }
}
