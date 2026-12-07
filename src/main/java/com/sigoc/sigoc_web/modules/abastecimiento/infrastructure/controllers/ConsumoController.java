package com.sigoc.sigoc_web.modules.abastecimiento.infrastructure.controllers;

import com.sigoc.sigoc_web.domain.models.UsuarioSesion;
import com.sigoc.sigoc_web.modules.abastecimiento.domain.ports.in.GestionarConsumoUseCase;
import com.sigoc.sigoc_web.modules.abastecimiento.infrastructure.controllers.dto.ConsumoDtos.*;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * CU-08: Consumos de materiales por partida y verificación de alerta de stock mínimo.
 */
@RestController
@RequestMapping("/api/consumos")
public class ConsumoController {

    private final GestionarConsumoUseCase gestionarConsumo;

    public ConsumoController(GestionarConsumoUseCase gestionarConsumo) {
        this.gestionarConsumo = gestionarConsumo;
    }

    @GetMapping
    public List<ConsumoResponse> listar(UsuarioSesion actor, @RequestParam(required = false) Integer idPartida) {
        return gestionarConsumo.listar(actor, idPartida).stream().map(ConsumoResponse::de).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RegistroConsumoResponse registrar(UsuarioSesion actor, @Valid @RequestBody RegistrarConsumoRequest body) {
        var res = gestionarConsumo.registrar(
                actor, body.idMaterial(), body.idPartida(), body.fechaConsumo(), body.cantidad());
        return new RegistroConsumoResponse(
                ConsumoResponse.de(res.consumo()),
                res.stockResultante(),
                res.alertaStockMinimo(), res.desvioPorcentual(), res.alertaSobreconsumo()
        );
    }

    @GetMapping("/acumulado")
    public ConsumoAcumuladoResponse acumulado(UsuarioSesion actor,
                                              @RequestParam Integer idPartida,
                                              @RequestParam Integer idMaterial) {
        return new ConsumoAcumuladoResponse(
                idPartida, idMaterial, gestionarConsumo.obtenerAcumulado(actor, idPartida, idMaterial));
    }
    public record AutorizarRequest(@jakarta.validation.constraints.NotNull Integer idPartida,
            @jakarta.validation.constraints.NotNull Integer idMaterial, @jakarta.validation.constraints.NotNull java.math.BigDecimal limite,
            @jakarta.validation.constraints.NotNull java.time.LocalDate validoHasta,
            @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max=300) String motivo) {}
    @PostMapping("/autorizaciones")
    @ResponseStatus(HttpStatus.CREATED)
    public java.util.Map<String,Long> autorizar(UsuarioSesion actor,@Valid @RequestBody AutorizarRequest body) {
        return java.util.Map.of("idAutorizacion",gestionarConsumo.autorizar(actor,body.idPartida(),body.idMaterial(),body.limite(),body.validoHasta(),body.motivo()));
    }

    @GetMapping("/desvio")
    public GestionarConsumoUseCase.EvaluacionConsumo evaluar(UsuarioSesion actor,@RequestParam Integer idPartida,
            @RequestParam Integer idMaterial,@RequestParam java.math.BigDecimal cantidad) {
        return gestionarConsumo.evaluar(actor,idPartida,idMaterial,cantidad);
    }

}
