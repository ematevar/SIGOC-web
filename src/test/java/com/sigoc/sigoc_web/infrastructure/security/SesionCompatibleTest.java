package com.sigoc.sigoc_web.infrastructure.security;
import com.sigoc.sigoc_web.support.autorizacion.api.SesionHttp;
import com.sigoc.sigoc_web.domain.models.UsuarioSesion;
import com.sigoc.sigoc_web.domain.models.RolSistema;
import java.io.ObjectInputStream;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import static org.junit.jupiter.api.Assertions.*;
/** Fixture producido con las clases del binario publicado antes de FASE-3. */
class SesionCompatibleTest {
    @Test void sesionAnteriorSeDeserializaYConservaAtributoRolYCsrf() throws Exception {
        try(var input=new ObjectInputStream(getClass().getResourceAsStream("/fase3/sesion-previa.bin"))) {
            var actor=(UsuarioSesion)input.readObject();
            assertEquals("com.sigoc.sigoc_web.domain.models.UsuarioSesion",actor.getClass().getName());
            assertEquals("com.sigoc.sigoc_web.domain.models.RolSistema",actor.rol().getClass().getName());
            assertEquals(4,actor.idUsuario());assertEquals("contador-previo",actor.username());
            assertEquals(RolSistema.CONTADOR,actor.rol());assertFalse(actor.requiereCambioClave());
            var request=new MockHttpServletRequest();request.getSession().setAttribute("SIGOC_USUARIO",actor);
            request.getSession().setAttribute("SIGOC_CSRF","token-previo");
            assertEquals(actor,SesionHttp.usuario(request));
            assertEquals("token-previo",SesionHttp.obtenerOCrearCsrfToken(request));
        }
    }
}
