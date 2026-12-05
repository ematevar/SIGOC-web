package com.sigoc.sigoc_web.bootstrap.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Cabeceras de seguridad HTTP. Se ejecuta antes que los filtros de transporte y de
 * límite de solicitudes para que sus rechazos (403, 429) también las lleven.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 5)
public final class CabecerasSeguridadFilter extends OncePerRequestFilter {

    /**
     * Scripts solo desde el propio origen. Los estilos en línea siguen permitidos porque
     * las vistas usan atributos style; Google Fonts es el único origen externo.
     */
    static final String POLITICA_CONTENIDO = String.join("; ",
            "default-src 'self'",
            "script-src 'self'",
            "style-src 'self' 'unsafe-inline' https://fonts.googleapis.com",
            "font-src 'self' https://fonts.gstatic.com",
            "img-src 'self' data: blob:",
            "media-src 'self' blob:",
            "connect-src 'self'",
            "object-src 'none'",
            "base-uri 'self'",
            "form-action 'self'",
            "frame-ancestors 'none'");

    private final long hstsSegundos;

    public CabecerasSeguridadFilter(@Value("${sigoc.web.hsts-segundos:0}") long hstsSegundos) {
        this.hstsSegundos = hstsSegundos;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        response.setHeader("Content-Security-Policy", POLITICA_CONTENIDO);
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("X-Frame-Options", "DENY");
        // El token de cobro viaja en la URL: no debe salir como Referer.
        response.setHeader("Referrer-Policy", "no-referrer");
        // La cámara solo la usa la propia aplicación (enrolamiento y marcación facial).
        response.setHeader("Permissions-Policy", "camera=(self), microphone=(), geolocation=()");
        if (request.getRequestURI().startsWith(request.getContextPath() + "/api/")) {
            response.setHeader("Cache-Control", "no-store");
        }
        if (hstsSegundos > 0 && request.isSecure()) {
            response.setHeader("Strict-Transport-Security", "max-age=" + hstsSegundos);
        }
        chain.doFilter(request, response);
    }
}
