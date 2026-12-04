package com.sigoc.sigoc_web.modules.personal.infrastructure.controllers;

import com.sigoc.sigoc_web.domain.models.UsuarioSesion;
import com.sigoc.sigoc_web.modules.personal.domain.models.TipoMarcacion;
import com.sigoc.sigoc_web.modules.personal.domain.ports.in.TerminalAsistenciaUseCase;
import com.sigoc.sigoc_web.modules.personal.domain.ports.in.MarcarAsistenciaFacialUseCase;
import com.sigoc.sigoc_web.modules.personal.infrastructure.controllers.dto.BiometriaDtos.*;
import com.sigoc.sigoc_web.shared.kernel.exceptions.AccesoDenegadoException;
import com.sigoc.sigoc_web.support.autorizacion.api.PoliticaAcceso;
import com.sigoc.sigoc_web.support.autorizacion.api.SesionHttp;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.web.bind.annotation.*;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

/** El navegador habilitado queda restringido a una obra y pierde acceso al panel. */
@RestController
@RequestMapping("/api/terminal-asistencia")
public class TerminalAsistenciaController {
    private static final String RETO_TERMINAL="SIGOC_RETO_TERMINAL";
    private final TerminalAsistenciaUseCase terminales;
    private final MarcarAsistenciaFacialUseCase facial;
    private final Clock clock;
    public TerminalAsistenciaController(TerminalAsistenciaUseCase terminales, MarcarAsistenciaFacialUseCase facial, Clock clock) {
        this.terminales=terminales; this.facial=facial; this.clock=clock;
    }
    public record EstadoTerminal(boolean habilitado, Integer idObra, String nombreObra, Instant expiraEn, List<String> metodos, String csrfToken) {}
    public record ActivarRequest(@NotNull @Positive Integer idObra) {}
    public record MarcarRequest(@NotBlank @Size(max=100) String idReto, @NotNull TipoMarcacion tipo,
            @NotEmpty @Size(max=8) List<@NotNull @Valid CapturaRequest> capturas) {}

    @GetMapping
    public EstadoTerminal estado(UsuarioSesion actor, HttpServletRequest request, HttpServletResponse response) {
        PoliticaAcceso.verificar(actor, PoliticaAcceso.Permiso.MARCAR_ASISTENCIA_FACIAL);
        response.setHeader("Cache-Control","no-store");
        var terminal=SesionHttp.terminal(request);
        return new EstadoTerminal(terminal!=null,terminal==null?null:terminal.idObra(),terminal==null?null:terminal.nombreObra(),
                terminal==null?null:terminal.expiraEn(),List.of("FACIAL"),SesionHttp.obtenerOCrearCsrfToken(request));
    }
    @PostMapping("/activar")
    public EstadoTerminal activar(UsuarioSesion actor, @Valid @RequestBody ActivarRequest body,
            HttpServletRequest request, HttpServletResponse response) {
        var autorizacion=terminales.autorizar(actor,body.idObra());
        // Comprobar disponibilidad antes de convertir la sesión administrativa en terminal.
        facial.emitirReto(actor);
        SesionHttp.habilitarTerminal(request,new SesionHttp.TerminalAsistencia(autorizacion.idObra(),autorizacion.nombreObra(),clock.instant().plus(Duration.ofHours(8))));
        return estado(actor,request,response);
    }
    @PostMapping("/retos")
    public RetoResponse reto(UsuarioSesion actor, HttpServletRequest request) {
        exigirTerminal(request);
        var reto=facial.emitirReto(actor);
        request.getSession(false).setAttribute(RETO_TERMINAL,reto.idReto());
        return RetoResponse.de(reto);
    }
    @PostMapping("/marcar")
    public MarcacionFacialResponse marcar(UsuarioSesion actor, @Valid @RequestBody MarcarRequest body, HttpServletRequest request) {
        var terminal=exigirTerminal(request);
        var session=request.getSession(false);
        synchronized(session) {
            Object reto=session.getAttribute(RETO_TERMINAL);
            if(!body.idReto().equals(reto)) throw new AccesoDenegadoException("El reto no pertenece a este terminal o ya fue usado.");
            session.removeAttribute(RETO_TERMINAL);
        }
        // Obra fijada en el servidor. El terminal nunca confirma coincidencias dudosas.
        return MarcacionFacialResponse.de(facial.marcar(actor,body.idReto(),terminal.idObra(),body.tipo(),
                body.capturas().stream().map(CapturaRequest::aDominio).toList(),null));
    }
    @PostMapping("/cerrar")
    @ResponseStatus(org.springframework.http.HttpStatus.NO_CONTENT)
    public void cerrar(UsuarioSesion actor,HttpServletRequest request) {
        var terminal=exigirTerminal(request);
        try {terminales.cerrar(actor,terminal.idObra());} finally {SesionHttp.invalidar(request);}
    }
    private SesionHttp.TerminalAsistencia exigirTerminal(HttpServletRequest request) {
        var terminal=SesionHttp.terminal(request);
        if(terminal==null || !clock.instant().isBefore(terminal.expiraEn())) throw new AccesoDenegadoException("Solicita al residente que habilite el terminal.");
        return terminal;
    }
}
