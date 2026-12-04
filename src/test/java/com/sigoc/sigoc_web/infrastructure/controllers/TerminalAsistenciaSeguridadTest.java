package com.sigoc.sigoc_web.infrastructure.controllers;

import com.sigoc.sigoc_web.bootstrap.web.GlobalExceptionHandler;
import com.sigoc.sigoc_web.bootstrap.web.UsuarioSesionArgumentResolver;
import com.sigoc.sigoc_web.domain.models.*;
import com.sigoc.sigoc_web.modules.identidad.domain.models.Usuario;
import com.sigoc.sigoc_web.modules.identidad.domain.ports.out.ConsultaUsuarioSesionPort;
import com.sigoc.sigoc_web.modules.identidad.infrastructure.security.AutenticacionInterceptor;
import com.sigoc.sigoc_web.modules.personal.domain.models.*;
import com.sigoc.sigoc_web.modules.personal.domain.ports.in.*;
import com.sigoc.sigoc_web.modules.personal.infrastructure.controllers.TerminalAsistenciaController;
import com.sigoc.sigoc_web.support.autorizacion.api.SesionHttp;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class TerminalAsistenciaSeguridadTest {
    private final Instant ahora=Instant.parse("2026-12-04T15:00:00Z");
    private final Clock clock=Clock.fixed(ahora,ZoneOffset.UTC);
    private final UsuarioSesion actor=new UsuarioSesion(3,"res","Residente",RolSistema.RESIDENTE,false);
    private final ConsultaUsuarioSesionPort usuarios=mock(ConsultaUsuarioSesionPort.class);
    private final TerminalAsistenciaUseCase terminales=mock(TerminalAsistenciaUseCase.class);
    private final MarcarAsistenciaFacialUseCase facial=mock(MarcarAsistenciaFacialUseCase.class);
    private MockMvc mvc;
    private MockHttpSession session;
    @BeforeEach void preparar() {
        var usuario=new Usuario(); usuario.setIdUsuario(3); usuario.setRol("RESIDENTE");
        when(usuarios.findHabilitadoByLogin("res")).thenReturn(Optional.of(usuario));
        session=new MockHttpSession();session.setAttribute(SesionHttp.ATTR_USUARIO,actor);session.setAttribute(SesionHttp.ATTR_CSRF,"csrf-prueba");
        mvc=MockMvcBuilders.standaloneSetup(new TerminalAsistenciaController(terminales,facial,clock),new RutasGenerales())
                .setCustomArgumentResolvers(new UsuarioSesionArgumentResolver())
                .addInterceptors(new AutenticacionInterceptor(usuarios,clock)).setControllerAdvice(new GlobalExceptionHandler(mock(com.sigoc.sigoc_web.support.auditoria.api.AuditoriaEventoPort.class),clock)).build();
    }
    private void habilitar() {session.setAttribute(SesionHttp.ATTR_TERMINAL,new SesionHttp.TerminalAsistencia(100,"Obra autorizada",ahora.plusSeconds(3600)));}

    @Test void exigeSesionYCrsfParaHabilitar() throws Exception {
        mvc.perform(get("/api/terminal-asistencia")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/terminal-asistencia/activar").session(session).contentType("application/json").content("{\"idObra\":100}"))
                .andExpect(status().isForbidden());
        verifyNoInteractions(terminales);
    }
    @Test void habilitarRotaSesionYCsrfYFijaObraYVencimiento() throws Exception {
        String anterior=session.getId();
        when(terminales.autorizar(actor,100)).thenReturn(new TerminalAsistenciaUseCase.TerminalAutorizado(100,"Obra autorizada"));
        mvc.perform(post("/api/terminal-asistencia/activar").session(session).header("X-CSRF-TOKEN","csrf-prueba")
                .contentType("application/json").content("{\"idObra\":100}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.habilitado").value(true)).andExpect(jsonPath("$.idObra").value(100));
        assertNotEquals(anterior,session.getId());assertNotEquals("csrf-prueba",session.getAttribute(SesionHttp.ATTR_CSRF));
        assertEquals(ahora.plus(Duration.ofHours(8)),((SesionHttp.TerminalAsistencia)session.getAttribute(SesionHttp.ATTR_TERMINAL)).expiraEn());
    }
    @Test void terminalNoAccedeAPanelNiAPIsGeneralesNiSeReactiva() throws Exception {
        habilitar();
        for(String ruta:List.of("/api/empleados","/api/obras","/api/auth/sesion","/api/public/pagos/codigo","/api/asistencias"))
            mvc.perform(get(ruta).session(session)).andExpect(status().isForbidden());
        mvc.perform(post("/api/terminal-asistencia/activar").session(session).header("X-CSRF-TOKEN","csrf-prueba").contentType("application/json").content("{\"idObra\":200}"))
                .andExpect(status().isForbidden());
        verifyNoInteractions(terminales,facial);
    }
    @Test void vencimientoYDesactivacionRevocanElAcceso() throws Exception {
        session.setAttribute(SesionHttp.ATTR_TERMINAL,new SesionHttp.TerminalAsistencia(100,"Obra",ahora));
        mvc.perform(get("/api/terminal-asistencia").session(session)).andExpect(status().isUnauthorized());
        assertTrue(session.isInvalid());
    }
    @Test void cuentaDesactivadaNoPuedeUsarTerminal() throws Exception {
        habilitar();when(usuarios.findHabilitadoByLogin("res")).thenReturn(Optional.empty());
        mvc.perform(get("/api/terminal-asistencia").session(session)).andExpect(status().isUnauthorized());
        assertTrue(session.isInvalid());
    }
    @Test void marcarUsaObraDelServidorSinConfirmacionYConsumeReto() throws Exception {
        habilitar();
        when(facial.emitirReto(actor)).thenReturn(new RetoVida("reto-terminal",List.of(PasoVida.FRENTE,PasoVida.GIRO_DERECHA),3,ahora.plusSeconds(45)));
        when(facial.marcar(eq(actor),eq("reto-terminal"),eq(100),eq(TipoMarcacion.ENTRADA),anyList(),isNull()))
                .thenReturn(new ResultadoMarcacionFacial(null,null,0,ClasificacionCoincidencia.RECHAZADO));
        mvc.perform(post("/api/terminal-asistencia/retos").session(session).header("X-CSRF-TOKEN","csrf-prueba")).andExpect(status().isOk());
        String body="{\"idReto\":\"reto-terminal\",\"idObra\":999,\"idEmpleadoConfirmado\":500,\"tipo\":\"ENTRADA\",\"capturas\":[{\"paso\":\"FRENTE\",\"imagenBase64\":\"/9j/AA==\"}]}";
        mvc.perform(post("/api/terminal-asistencia/marcar").session(session).header("X-CSRF-TOKEN","csrf-prueba").contentType("application/json").content(body)).andExpect(status().isOk());
        mvc.perform(post("/api/terminal-asistencia/marcar").session(session).header("X-CSRF-TOKEN","csrf-prueba").contentType("application/json").content(body)).andExpect(status().isForbidden());
        verify(facial,times(1)).marcar(eq(actor),eq("reto-terminal"),eq(100),eq(TipoMarcacion.ENTRADA),anyList(),isNull());
    }
    @Test void cerrarInvalidaTodaLaSesion() throws Exception {
        habilitar();
        mvc.perform(post("/api/terminal-asistencia/cerrar").session(session).header("X-CSRF-TOKEN","csrf-prueba")).andExpect(status().isNoContent());
        verify(terminales).cerrar(actor,100);assertTrue(session.isInvalid());
    }
    @org.springframework.web.bind.annotation.RestController
    static class RutasGenerales {
        @org.springframework.web.bind.annotation.GetMapping({"/api/empleados","/api/obras","/api/auth/sesion","/api/public/pagos/codigo","/api/asistencias"})
        public String privada() { return "Esta ruta no debe ejecutarse desde el terminal"; }
    }

}
