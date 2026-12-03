package com.sigoc.sigoc_web.support.clientes.infrastructure.controllers;

import com.sigoc.sigoc_web.domain.models.UsuarioSesion;
import com.sigoc.sigoc_web.support.clientes.api.ClientesAdministracionApi;
import com.sigoc.sigoc_web.support.clientes.infrastructure.controllers.dto.ClientesDtos.ClienteResponse;
import com.sigoc.sigoc_web.support.clientes.infrastructure.controllers.dto.ClientesDtos.GuardarClienteRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * CU-17: Gestión de clientes contratantes con validación DNI/RUC y teléfono.
 */
@RestController
@RequestMapping("/api/clientes")
public class ClienteController {

    private final ClientesAdministracionApi gestionarCliente;

    public ClienteController(ClientesAdministracionApi gestionarCliente) {
        this.gestionarCliente = gestionarCliente;
    }

    @GetMapping
    public List<ClienteResponse> listar(UsuarioSesion actor) {
        return gestionarCliente.listar(actor).stream().map(ClienteResponse::de).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ClienteResponse crear(UsuarioSesion actor, @Valid @RequestBody GuardarClienteRequest body) {
        return ClienteResponse.de(gestionarCliente.guardar(
                actor, null, body.tipoDocumento(), body.numeroDocumento(),
                body.nombreRazonSocial(), body.telefono(), body.correo(), body.direccion()));
    }

    @PutMapping("/{id}")
    public ClienteResponse actualizar(UsuarioSesion actor, @PathVariable Integer id,
                                      @Valid @RequestBody GuardarClienteRequest body) {
        return ClienteResponse.de(gestionarCliente.guardar(
                actor, id, body.tipoDocumento(), body.numeroDocumento(),
                body.nombreRazonSocial(), body.telefono(), body.correo(), body.direccion()));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(UsuarioSesion actor, @PathVariable Integer id) {
        gestionarCliente.eliminar(actor, id);
        return ResponseEntity.noContent().build();
    }
}
