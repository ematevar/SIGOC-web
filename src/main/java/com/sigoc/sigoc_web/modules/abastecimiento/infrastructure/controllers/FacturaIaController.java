package com.sigoc.sigoc_web.modules.abastecimiento.infrastructure.controllers;

import com.sigoc.sigoc_web.domain.models.UsuarioSesion;
import com.sigoc.sigoc_web.modules.abastecimiento.domain.ports.in.LeerFacturaUseCase;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

/** Propuesta de compra a partir de la foto o PDF de una factura (ALMACENERO). No guarda nada. */
@RestController
@RequestMapping("/api/ia/facturas")
public class FacturaIaController {

    private final LeerFacturaUseCase leerFactura;

    public FacturaIaController(LeerFacturaUseCase leerFactura) {
        this.leerFactura = leerFactura;
    }

    @PostMapping(value = "/lecturas", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public LeerFacturaUseCase.Propuesta leer(UsuarioSesion actor, @RequestPart("archivo") MultipartFile archivo)
            throws IOException {
        return leerFactura.leer(actor, archivo.getBytes());
    }
}
