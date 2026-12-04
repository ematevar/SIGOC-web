package com.sigoc.sigoc_web.modules.identidad.infrastructure.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;

/** El perfil seguro rechaza HTTP antes de procesar credenciales o datos de pago. */
@Component
@org.springframework.core.annotation.Order(org.springframework.core.Ordered.HIGHEST_PRECEDENCE + 10)
public final class TransporteSeguroFilter extends OncePerRequestFilter {
    private final boolean exigirHttps;
    public TransporteSeguroFilter(@Value("${sigoc.web.exigir-https:false}") boolean exigirHttps) {
        this.exigirHttps = exigirHttps;
    }
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (exigirHttps && !request.isSecure() && !"/actuator/health".equals(request.getRequestURI())) {
            response.setStatus(403);
            response.setContentType("application/json");
            response.getWriter().write("{\"mensaje\":\"Esta operación requiere HTTPS.\"}");
            return;
        }
        chain.doFilter(request, response);
    }
}
