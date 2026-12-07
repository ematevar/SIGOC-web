package com.sigoc.notificaciones.infrastructure.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/** Todo exige la clave de SIGOC, salvo la sonda de salud. Sin clave configurada falla cerrado. */
@Component
public class ClaveInternaFilter extends OncePerRequestFilter {

    private final byte[] clave;

    public ClaveInternaFilter(@Value("${notificaciones.clave-interna:}") String clave) {
        this.clave = clave.trim().getBytes(StandardCharsets.UTF_8);
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return "/actuator/health".equals(request.getRequestURI());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String recibida = request.getHeader("X-Api-Key");
        if (clave.length == 0 || recibida == null
                || !MessageDigest.isEqual(clave, recibida.getBytes(StandardCharsets.UTF_8))) {
            response.setStatus(clave.length == 0 ? 503 : 401);
            return;
        }
        chain.doFilter(request, response);
    }
}
