package com.sigoc.sigoc_web.modules.finanzas.infrastructure.controllers;

import com.sigoc.sigoc_web.domain.models.UsuarioSesion;
import com.sigoc.sigoc_web.modules.finanzas.domain.ports.in.GestionarEgresoUseCase;
import com.sigoc.sigoc_web.modules.finanzas.domain.ports.in.GestionarIngresoUseCase;
import com.sigoc.sigoc_web.modules.finanzas.infrastructure.controllers.dto.FinanzasDtos.*;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * CU-13, CU-14, CU-15: Ingresos, previsualización y cierre inmutable de planillas, y egresos.
 */
@RestController
@RequestMapping("/api/finanzas")
public class FinanzasController {

    private final GestionarIngresoUseCase gestionarIngreso;
    private final GestionarEgresoUseCase gestionarEgreso;

    public FinanzasController(GestionarIngresoUseCase gestionarIngreso,
                              GestionarEgresoUseCase gestionarEgreso) {
        this.gestionarIngreso = gestionarIngreso;
        this.gestionarEgreso = gestionarEgreso;
    }

    @GetMapping("/ingresos")
    public List<IngresoResponse> listarIngresos(UsuarioSesion actor,
                                                @RequestParam(required = false) Integer idObra) {
        return gestionarIngreso.listar(actor, idObra).stream().map(IngresoResponse::de).toList();
    }

    @PostMapping("/ingresos")
    @ResponseStatus(HttpStatus.CREATED)
    public IngresoResponse registrarIngreso(UsuarioSesion actor, @Valid @RequestBody IngresoRequest body) {
        return IngresoResponse.de(gestionarIngreso.registrar(
                actor, body.idObra(), body.fecha(), body.concepto(), body.monto()));
    }

    @GetMapping("/egresos")
    public List<EgresoResponse> listarEgresos(UsuarioSesion actor,
                                              @RequestParam(required = false) Integer idObra) {
        return gestionarEgreso.listar(actor, idObra).stream().map(EgresoResponse::de).toList();
    }

    @PostMapping("/egresos")
    @ResponseStatus(HttpStatus.CREATED)
    public EgresoResponse registrarEgreso(UsuarioSesion actor, @Valid @RequestBody EgresoRequest body) {
        return EgresoResponse.de(gestionarEgreso.registrar(
                actor, body.idObra(), body.fecha(), body.concepto(), body.monto()));
    }

    public record ImputacionRequest(Integer idPartida) {}
    @PutMapping("/egresos/{id}/partida")
    public EgresoResponse imputar(UsuarioSesion actor, @PathVariable Integer id,
                                 @RequestBody ImputacionRequest body) {
        return EgresoResponse.de(gestionarEgreso.imputar(actor,id,body.idPartida()));
    }

}
