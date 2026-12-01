package com.sigoc.sigoc_web.modules.personal.infrastructure.controllers;
import com.sigoc.sigoc_web.domain.models.UsuarioSesion;
import com.sigoc.sigoc_web.modules.personal.domain.ports.in.GestionarPlanillaUseCase;
import com.sigoc.sigoc_web.modules.personal.infrastructure.controllers.dto.PlanillaDtos.*;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import java.util.List;
/** Se registra al conmutar conjuntamente los mappings de planilla. */
@RestController
@RequestMapping("/api/finanzas/planillas")
public class PlanillaController {
    private final GestionarPlanillaUseCase gestionarPlanilla;
    public PlanillaController(GestionarPlanillaUseCase gestionarPlanilla) { this.gestionarPlanilla=gestionarPlanilla; }
    @GetMapping
    public List<CierrePlanillaResponse> listarCierres(UsuarioSesion actor,
                                                      @RequestParam(required = false) Integer idObra) {
        return gestionarPlanilla.listarCierres(actor, idObra).stream().map(CierrePlanillaResponse::de).toList();
    }

    @GetMapping("/preview")
    public GestionarPlanillaUseCase.ResumenPlanilla previsualizarPlanilla(UsuarioSesion actor,
                                                                          @RequestParam Integer idObra,
                                                                          @RequestParam LocalDate desde,
                                                                          @RequestParam LocalDate hasta) {
        return gestionarPlanilla.previsualizar(actor, idObra, desde, hasta);
    }

    @PostMapping("/cerrar")
    @ResponseStatus(HttpStatus.CREATED)
    public CierrePlanillaResponse cerrarPlanilla(UsuarioSesion actor,
                                                 @Valid @RequestBody CerrarPlanillaRequest body) {
        return CierrePlanillaResponse.de(gestionarPlanilla.cerrar(
                actor, body.idObra(), body.desde(), body.hasta()));
    }
}
