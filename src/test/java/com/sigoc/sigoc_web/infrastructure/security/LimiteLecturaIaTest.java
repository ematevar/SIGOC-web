package com.sigoc.sigoc_web.infrastructure.security;

import com.sigoc.sigoc_web.modules.identidad.infrastructure.security.LimiteSolicitudesPublicasFilter;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LimiteLecturaIaTest {

    @Test
    void permiteDiezLecturasPorMinutoYOrigenSinAfectarOtrasRutas() throws Exception {
        var filtro = new LimiteSolicitudesPublicasFilter(Clock.fixed(Instant.EPOCH, ZoneOffset.UTC));
        for (int i = 1; i <= 11; i++) {
            var res = new MockHttpServletResponse();
            filtro.doFilter(new MockHttpServletRequest("POST", "/api/ia/facturas/lecturas"), res, new MockFilterChain());
            assertEquals(i <= 10 ? 200 : 429, res.getStatus(), "solicitud " + i);
        }
        var otra = new MockHttpServletResponse();
        filtro.doFilter(new MockHttpServletRequest("GET", "/api/compras"), otra, new MockFilterChain());
        assertEquals(200, otra.getStatus());
    }
}
