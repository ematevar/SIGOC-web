package com.sigoc.sigoc_web.modules.obras.infrastructure.controllers;

import com.sigoc.sigoc_web.domain.models.UsuarioSesion;
import com.sigoc.sigoc_web.modules.obras.domain.ports.in.GestionarDependenciaUseCase;
import com.sigoc.sigoc_web.modules.obras.infrastructure.controllers.dto.DependenciaPartidaDtos.CrearDependenciaRequest;
import com.sigoc.sigoc_web.modules.obras.infrastructure.controllers.dto.DependenciaPartidaDtos.DependenciaResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class DependenciaPartidaController {

    private final GestionarDependenciaUseCase gestionarDependencia;

    public DependenciaPartidaController(GestionarDependenciaUseCase gestionarDependencia) {
        this.gestionarDependencia = gestionarDependencia;
    }

    @GetMapping("/api/obras/{idObra}/dependencias")
    public List<DependenciaResponse> listarPorObra(UsuarioSesion actor, @PathVariable Integer idObra) {
        return gestionarDependencia.listarPorObra(actor, idObra).stream()
                .map(DependenciaResponse::de)
                .toList();
    }

    @GetMapping("/api/partidas/{id}/dependencias")
    public List<DependenciaResponse> listarPorPartida(UsuarioSesion actor, @PathVariable Integer id) {
        return gestionarDependencia.listarPorPartida(actor, id).stream()
                .map(DependenciaResponse::de)
                .toList();
    }

    @PostMapping("/api/obras/{idObra}/dependencias")
    @ResponseStatus(HttpStatus.CREATED)
    public DependenciaResponse crear(UsuarioSesion actor,
                                     @PathVariable Integer idObra,
                                     @Valid @RequestBody CrearDependenciaRequest body) {
        return DependenciaResponse.de(gestionarDependencia.crear(
                actor, idObra, body.idPartidaOrigen(), body.idPartidaDestino(),
                body.tipo(), body.desfaseDias()));
    }

    @DeleteMapping("/api/partidas/dependencias/{idDependencia}")
    public ResponseEntity<Void> eliminar(UsuarioSesion actor, @PathVariable Integer idDependencia) {
        gestionarDependencia.eliminar(actor, idDependencia);
        return ResponseEntity.noContent().build();
    }
}
