package com.sigoc.notificaciones.infrastructure.web;

import com.sigoc.notificaciones.application.service.EnvioService;
import com.sigoc.notificaciones.application.service.VinculoService;
import com.sigoc.notificaciones.infrastructure.telegram.TelegramNoDisponibleException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.regex.Pattern;

/** Contrato v1 que consume SIGOC. El sujeto identifica una cuenta, p. ej. usuario:7. */
@RestController
@RequestMapping("/api/v1")
public class NotificacionController {

    private static final Pattern SUJETO = Pattern.compile("usuario:[1-9][0-9]{0,9}");
    private static final Pattern CLAVE = Pattern.compile("[A-Za-z0-9:_.-]{1,120}");

    private final VinculoService vinculos;
    private final EnvioService envios;

    public NotificacionController(VinculoService vinculos, EnvioService envios) {
        this.vinculos = vinculos;
        this.envios = envios;
    }

    public record EstadoVinculo(boolean vinculado) {
    }

    public record Mensaje(List<String> destinatarios, String clave, String texto) {
    }

    public record Encolados(int encolados) {
    }

    @PutMapping("/vinculos/{sujeto}")
    public VinculoService.Enlace crear(@PathVariable("sujeto") String sujeto) {
        return vinculos.crearEnlace(validar(sujeto));
    }

    @GetMapping("/vinculos/{sujeto}")
    public EstadoVinculo estado(@PathVariable("sujeto") String sujeto) {
        return new EstadoVinculo(vinculos.vinculado(validar(sujeto)));
    }

    @DeleteMapping("/vinculos/{sujeto}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminar(@PathVariable("sujeto") String sujeto) {
        vinculos.eliminar(validar(sujeto));
    }

    @PostMapping("/mensajes")
    public Encolados enviar(@RequestBody Mensaje mensaje) {
        if (mensaje.destinatarios() == null || mensaje.destinatarios().size() > 500
                || mensaje.clave() == null || !CLAVE.matcher(mensaje.clave()).matches()
                || mensaje.texto() == null || mensaje.texto().isBlank() || mensaje.texto().length() > 1000) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        mensaje.destinatarios().forEach(NotificacionController::validar);
        return new Encolados(envios.encolar(mensaje.destinatarios(), mensaje.clave(), mensaje.texto()));
    }

    /** Solo el estado: sin detalles del proveedor. */
    @ExceptionHandler(TelegramNoDisponibleException.class)
    @ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE)
    public void telegramNoDisponible() {
    }

    private static String validar(String sujeto) {
        if (sujeto == null || !SUJETO.matcher(sujeto).matches()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        return sujeto;
    }
}
