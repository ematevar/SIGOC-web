package com.sigoc.sigoc_web.read.reportes.infrastructure.controllers;

import com.sigoc.sigoc_web.domain.models.UsuarioSesion;
import com.sigoc.sigoc_web.read.reportes.api.FormatoExportacion;
import com.sigoc.sigoc_web.read.reportes.api.GenerarReporteInteligenteUseCase;
import com.sigoc.sigoc_web.read.reportes.api.TipoReporteInteligente;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Reportes inteligentes (GERENTE y CONTADOR). Solo lectura. */
@RestController
@RequestMapping("/api/reportes-inteligentes")
public class ReporteInteligenteController {

    private final GenerarReporteInteligenteUseCase reportes;

    public ReporteInteligenteController(GenerarReporteInteligenteUseCase reportes) {
        this.reportes = reportes;
    }

    @GetMapping
    public GenerarReporteInteligenteUseCase.Resultado generar(UsuarioSesion actor, @RequestParam String tipo) {
        return reportes.generar(actor, TipoReporteInteligente.desdeParametro(tipo));
    }

    @GetMapping("/exportar")
    public ResponseEntity<byte[]> exportar(UsuarioSesion actor, @RequestParam String tipo,
                                           @RequestParam String formato) {
        TipoReporteInteligente elegido = TipoReporteInteligente.desdeParametro(tipo);
        FormatoExportacion salida = FormatoExportacion.desdeParametro(formato);
        byte[] contenido = reportes.exportar(actor, elegido, salida);
        String nombre = "inteligente_" + elegido.name().toLowerCase() + "." + salida.getExtension();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(salida.getContentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(nombre).build().toString())
                .body(contenido);
    }
}
