package com.sigoc.sigoc_web.modules.identidad.infrastructure.security;
import com.sigoc.sigoc_web.support.auditoria.api.ContextoAuditoria;
import com.sigoc.sigoc_web.support.autorizacion.api.SesionHttp;

import com.sigoc.sigoc_web.domain.models.RolSistema;
import com.sigoc.sigoc_web.modules.identidad.domain.models.Usuario;
import com.sigoc.sigoc_web.domain.models.UsuarioSesion;
import com.sigoc.sigoc_web.modules.identidad.domain.ports.out.ConsultaUsuarioSesionPort;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.Set;

/**
 * Primera capa de control (RF-01, RNF-07, C12, C13):
 * - Exige sesión iniciada en /api/** (salvo rutas públicas).
 * - Revalida contra BD que la cuenta siga activa y conserve su rol actual.
 * - Verifica token CSRF en operaciones que modifican estado.
 * - Bloquea operaciones mientras el usuario conserve la contraseña inicial.
 */
@Component
public class AutenticacionInterceptor implements HandlerInterceptor {

    static final Set<String> RUTAS_PUBLICAS = Set.of("/api/auth/captcha", "/api/auth/login", "/actuator/health");
    static final String PREFIJO_PUBLICO = "/api/public/";
    static final Set<String> PREFIJOS_SOLO_ADMIN = Set.of("/actuator/", "/swagger-ui", "/v3/api-docs");
    static final Set<String> RUTAS_CON_CLAVE_INICIAL = Set.of("/api/auth/cambiar-clave", "/api/auth/logout", "/api/auth/sesion");
    static final Set<String> METODOS_SEGUROS = Set.of("GET", "HEAD", "OPTIONS");
    public static final String HEADER_CSRF = "X-CSRF-TOKEN";

    private final ConsultaUsuarioSesionPort usuarioPort;
    private final java.time.Clock clock;
    private static final Set<String> RUTAS_TERMINAL = Set.of("GET /api/terminal-asistencia", "POST /api/terminal-asistencia/retos", "POST /api/terminal-asistencia/marcar", "POST /api/terminal-asistencia/cerrar");

    public AutenticacionInterceptor(ConsultaUsuarioSesionPort usuarioPort) {
        this(usuarioPort, java.time.Clock.systemUTC());
    }

    @org.springframework.beans.factory.annotation.Autowired
    public AutenticacionInterceptor(ConsultaUsuarioSesionPort usuarioPort, java.time.Clock clock) {
        this.usuarioPort = usuarioPort;
        this.clock = clock;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        String ruta = request.getRequestURI().substring(request.getContextPath().length());
        var terminal = SesionHttp.terminal(request);
        if (terminal != null) {
            if (!clock.instant().isBefore(terminal.expiraEn())) {
                SesionHttp.invalidar(request);
                escribirError(response, HttpStatus.UNAUTHORIZED, "La autorización del terminal venció. Solicita al residente que lo habilite nuevamente.");
                return false;
            }
            if (!RUTAS_TERMINAL.contains(request.getMethod().toUpperCase()+" "+ruta)) {
                escribirError(response, HttpStatus.FORBIDDEN, "Este terminal solo permite marcar asistencia. Cierra el terminal para iniciar otra sesión.");
                return false;
            }
        }
        if (RUTAS_PUBLICAS.contains(ruta) || ruta.startsWith(PREFIJO_PUBLICO) || "OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        UsuarioSesion usuario = SesionHttp.usuario(request);
        if (usuario == null) {
            escribirError(response, HttpStatus.UNAUTHORIZED, "Debe iniciar sesión para continuar.");
            return false;
        }
        if (!sigueHabilitado(usuario)) {
            SesionHttp.invalidar(request);
            escribirError(response, HttpStatus.UNAUTHORIZED, "Su cuenta fue desactivada o su rol cambió. Inicie sesión nuevamente.");
            return false;
        }
        if (!METODOS_SEGUROS.contains(request.getMethod().toUpperCase()) && !csrfValido(request)) {
            escribirError(response, HttpStatus.FORBIDDEN, "Token de seguridad CSRF inválido o ausente. Recargue la página.");
            return false;
        }
        if (usuario.requiereCambioClave() && !RUTAS_CON_CLAVE_INICIAL.contains(ruta)) {
            escribirError(response, HttpStatus.FORBIDDEN, "Debe cambiar la contraseña inicial antes de usar el sistema.");
            return false;
        }
        if (esRutaSoloAdmin(ruta) && usuario.rol() != RolSistema.ADMIN) {
            escribirError(response, HttpStatus.FORBIDDEN, "Solo el perfil ADMIN puede acceder a endpoints técnicos y documentación OpenAPI.");
            return false;
        }
        ContextoAuditoria.fijarUsuario(usuario.idUsuario());
        return true;
    }

    private boolean esRutaSoloAdmin(String ruta) {
        return ruta.equals("/api/roles") || ruta.startsWith("/api/roles/") || PREFIJOS_SOLO_ADMIN.stream().anyMatch(ruta::startsWith);
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        ContextoAuditoria.limpiar();
    }

    private boolean sigueHabilitado(UsuarioSesion sesion) {
        Optional<Usuario> actual = usuarioPort.findHabilitadoByLogin(sesion.username());
        if (actual.isEmpty()) {
            return false;
        }
        Usuario db = actual.get();
        if (!db.getIdUsuario().equals(sesion.idUsuario())) {
            return false;
        }
        return RolSistema.desde(db.getRol()).map(r -> r == sesion.rol()).orElse(false);
    }

    private boolean csrfValido(HttpServletRequest request) {
        String esperado = SesionHttp.obtenerOCrearCsrfToken(request);
        String recibido = request.getHeader(HEADER_CSRF);
        if (esperado == null || recibido == null) {
            return false;
        }
        return MessageDigest.isEqual(esperado.getBytes(StandardCharsets.UTF_8), recibido.getBytes(StandardCharsets.UTF_8));
    }

    private void escribirError(HttpServletResponse response, HttpStatus status, String mensaje) throws Exception {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write("{\"status\":" + status.value() + ",\"mensaje\":\"" + mensaje.replace("\"", "\\\"") + "\",\"timestamp\":\"" + LocalDateTime.now() + "\"}");
    }
}
