package com.sigoc.inteligencia.infrastructure.web;

import com.sigoc.inteligencia.application.port.in.LeerFacturaUseCase;
import com.sigoc.inteligencia.domain.exception.DocumentoInvalidoException;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

/**
 * Contrato v1 que consume SIGOC. Devuelve una propuesta de datos; no guarda nada.
 * Todas las rutas /api/** exigen la cabecera X-Api-Key (ver ClaveInternaFilter).
 */
@RestController
@RequestMapping("/api/v1")
public class FacturaController {

    private final LeerFacturaUseCase leerFactura;

    public FacturaController(LeerFacturaUseCase leerFactura) {
        this.leerFactura = leerFactura;
    }

    @PostMapping(path = "/facturas/lecturas", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public LecturaFacturaResponse leer(@RequestPart("archivo") MultipartFile archivo) {
        byte[] bytes;
        try {
            bytes = archivo.getBytes();
        } catch (IOException e) {
            throw new DocumentoInvalidoException("No se pudo leer el archivo enviado.");
        }
        return LecturaFacturaResponse.de(leerFactura.leer(bytes));
    }

    @GetMapping("/estado")
    public EstadoResponse estado() {
        return new EstadoResponse("ms-inteligencia", "v1",
                leerFactura.lectorDisponible() ? "DISPONIBLE" : "NO_CONFIGURADA");
    }

    public record EstadoResponse(String servicio, String contrato, String lecturaFacturas) {
    }
}
