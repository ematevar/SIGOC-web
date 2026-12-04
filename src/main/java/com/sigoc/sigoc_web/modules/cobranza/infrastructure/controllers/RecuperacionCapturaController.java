package com.sigoc.sigoc_web.modules.cobranza.infrastructure.controllers;

import com.sigoc.sigoc_web.domain.models.UsuarioSesion;
import com.sigoc.sigoc_web.modules.cobranza.api.RecuperarCapturaUseCase;
import com.sigoc.sigoc_web.modules.cobranza.infrastructure.controllers.dto.ResolverCapturaRequest;
import com.sigoc.sigoc_web.shared.kernel.exceptions.ReglaNegocioException;
import com.sigoc.sigoc_web.support.autorizacion.api.PoliticaAcceso;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.io.IOException;
import java.util.List;
import java.util.UUID;

/** Sesión, rol y CSRF existentes; la evidencia jamás dispara otra captura al proveedor. */
@RestController
@RequestMapping("/api/pagos/capturas")
public class RecuperacionCapturaController {
    private static final long MAX_DOCUMENTO = 2L * 1024 * 1024;
    private final RecuperarCapturaUseCase recuperacion;
    public RecuperacionCapturaController(RecuperarCapturaUseCase recuperacion) { this.recuperacion=recuperacion; }

    @GetMapping("/pendientes")
    public List<RecuperarCapturaUseCase.Pendiente> pendientes(UsuarioSesion actor) {
        PoliticaAcceso.verificar(actor,PoliticaAcceso.Permiso.PROCESAR_PAGO);
        return recuperacion.pendientes(actor);
    }

    @PostMapping(value="/{idTentativa}/resolver",consumes=MediaType.MULTIPART_FORM_DATA_VALUE)
    public RecuperarCapturaUseCase.Resolucion resolver(UsuarioSesion actor,@PathVariable UUID idTentativa,
            @Valid @RequestPart("resolucion") ResolverCapturaRequest body,
            @RequestPart("documento") MultipartFile documento) throws IOException {
        PoliticaAcceso.verificar(actor,PoliticaAcceso.Permiso.PROCESAR_PAGO);
        if(documento.isEmpty())throw new ReglaNegocioException("Falta el documento de evidencia.");
        if(documento.getSize()>MAX_DOCUMENTO)
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.valueOf(413),"Evidencia mayor a 2 MB.");
        var evidencia=new RecuperarCapturaUseCase.Evidencia(body.proveedor(),body.orden(),body.captura(),
                body.monto(),body.moneda(),body.resultado(),body.referencia(),body.huellaSha256(),documento.getBytes());
        return recuperacion.resolver(actor,idTentativa.toString(),body.versionEsperada(),evidencia);
    }
}
