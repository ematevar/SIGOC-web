package com.sigoc.inteligencia.infrastructure.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * Solo SIGOC puede usar el servicio: toda ruta /api/** exige la cabecera X-Api-Key.
 * Sin clave configurada el servicio no atiende (falla cerrado, nunca abierto).
 */
public class ClaveInternaFilter extends OncePerRequestFilter {

    public static final String CABECERA = "X-Api-Key";

    private final byte[] clave;

    public ClaveInternaFilter(String clave) {
        this.clave = clave == null ? new byte[0] : clave.trim().getBytes(StandardCharsets.UTF_8);
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/api/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (clave.length == 0) {
            responder(response, HttpServletResponse.SC_SERVICE_UNAVAILABLE, "CLAVE_NO_CONFIGURADA",
                    "El servicio no tiene SERVICIO_CLAVE_INTERNA configurada.");
            return;
        }
        String recibida = request.getHeader(CABECERA);
        if (recibida == null || !MessageDigest.isEqual(clave, recibida.trim().getBytes(StandardCharsets.UTF_8))) {
            responder(response, HttpServletResponse.SC_UNAUTHORIZED, "NO_AUTORIZADO",
                    "Falta la clave interna o no es correcta.");
            return;
        }
        chain.doFilter(request, response);
    }

    private static void responder(HttpServletResponse response, int status, String codigo, String mensaje)
            throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write("{\"codigo\":\"" + codigo + "\",\"mensaje\":\"" + mensaje + "\"}");
    }
}
