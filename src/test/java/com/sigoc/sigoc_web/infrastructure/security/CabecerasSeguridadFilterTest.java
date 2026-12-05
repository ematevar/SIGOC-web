package com.sigoc.sigoc_web.infrastructure.security;

import com.sigoc.sigoc_web.bootstrap.web.CabecerasSeguridadFilter;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

class CabecerasSeguridadFilterTest {

    @Test
    void aplicaCabecerasYContinuaLaCadena() throws Exception {
        var req = new MockHttpServletRequest("GET", "/login");
        var res = new MockHttpServletResponse();
        var chain = new MockFilterChain();

        new CabecerasSeguridadFilter(0).doFilter(req, res, chain);

        assertNotNull(chain.getRequest());
        String csp = res.getHeader("Content-Security-Policy");
        assertTrue(csp.contains("script-src 'self';"), csp);
        assertTrue(csp.contains("frame-ancestors 'none'"), csp);
        assertFalse(csp.contains("unsafe-eval"), csp);
        assertEquals("nosniff", res.getHeader("X-Content-Type-Options"));
        assertEquals("DENY", res.getHeader("X-Frame-Options"));
        assertEquals("no-referrer", res.getHeader("Referrer-Policy"));
        assertEquals("camera=(self), microphone=(), geolocation=()", res.getHeader("Permissions-Policy"));
        assertNull(res.getHeader("Cache-Control"));
        assertNull(res.getHeader("Strict-Transport-Security"));
    }

    @Test
    void lasRespuestasDeApiNoSeAlmacenan() throws Exception {
        var res = new MockHttpServletResponse();
        new CabecerasSeguridadFilter(0).doFilter(
                new MockHttpServletRequest("GET", "/api/empleados"), res, new MockFilterChain());
        assertEquals("no-store", res.getHeader("Cache-Control"));
    }

    @Test
    void hstsSoloSeEnviaPorHttpsCuandoEstaHabilitado() throws Exception {
        for (boolean seguro : new boolean[]{true, false}) {
            var req = new MockHttpServletRequest("GET", "/login");
            req.setSecure(seguro);
            var res = new MockHttpServletResponse();
            new CabecerasSeguridadFilter(31_536_000).doFilter(req, res, new MockFilterChain());
            assertEquals(seguro ? "max-age=31536000" : null, res.getHeader("Strict-Transport-Security"));
        }
    }

    /** La CSP bloquea scripts en línea: una plantilla que los use dejaría de funcionar. */
    @Test
    void lasPlantillasNoUsanScriptsNiManejadoresEnLinea() throws Exception {
        var scriptEnLinea = Pattern.compile("<script(?![^>]*\\ssrc=)[^>]*>", Pattern.CASE_INSENSITIVE);
        var manejador = Pattern.compile("\\son[a-z]+\\s*=\\s*[\"']", Pattern.CASE_INSENSITIVE);
        try (var plantillas = Files.list(Path.of("src/main/resources/templates"))) {
            for (Path plantilla : plantillas.toList()) {
                String html = Files.readString(plantilla);
                assertFalse(scriptEnLinea.matcher(html).find(), plantilla.toString());
                assertFalse(manejador.matcher(html).find(), plantilla.toString());
            }
        }
    }
}
