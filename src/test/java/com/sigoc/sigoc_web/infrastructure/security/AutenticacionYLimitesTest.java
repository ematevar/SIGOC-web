package com.sigoc.sigoc_web.infrastructure.security;

import com.sigoc.sigoc_web.modules.identidad.application.usecases.AutenticarUsuario;
import com.sigoc.sigoc_web.modules.identidad.domain.ports.out.*;
import com.sigoc.sigoc_web.modules.identidad.domain.models.Usuario;
import com.sigoc.sigoc_web.modules.identidad.domain.services.CaptchaService;
import com.sigoc.sigoc_web.modules.identidad.infrastructure.security.LimiteSolicitudesPublicasFilter;
import com.sigoc.sigoc_web.modules.identidad.infrastructure.controllers.RolController;
import com.sigoc.sigoc_web.modules.identidad.domain.ports.in.GestionarUsuarioUseCase;
import com.sigoc.sigoc_web.modules.cobranza.infrastructure.adapters.OrigenIntentoPagoHttpAdapter;
import com.sigoc.sigoc_web.domain.models.*;
import com.sigoc.sigoc_web.shared.kernel.exceptions.*;
import org.springframework.mock.web.*;
import org.springframework.web.context.request.*;
import org.junit.jupiter.api.Test;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class AutenticacionYLimitesTest {
    @Test void usuarioInexistenteTambienEjecutaVerificacionDeHash(){
        var usuarios=mock(ConsultaUsuarioSesionPort.class);var hasher=mock(PasswordHasherPort.class);
        var captcha=mock(CaptchaService.class);var intentos=mock(IntentosLoginPort.class);
        when(hasher.hash(anyString())).thenReturn("hash-dummy");when(captcha.validar(any(),any())).thenReturn(true);
        when(usuarios.findHabilitadoByLogin("ausente")).thenReturn(Optional.empty());
        var auth=new AutenticarUsuario(usuarios,hasher,intentos,captcha,Clock.systemUTC());
        assertThrows(ReglaNegocioException.class,()->auth.iniciarSesionDesdeOrigen("ausente","incorrecta","a","a","192.0.2.1"));
        verify(hasher).verificar("incorrecta","hash-dummy");
    }
    @Test void fallosDesdeUnOrigenNoBloqueanLaCuentaParaOtro(){
        var usuarios=mock(ConsultaUsuarioSesionPort.class);var hasher=mock(PasswordHasherPort.class);var captcha=mock(CaptchaService.class);
        when(hasher.hash(anyString())).thenReturn("dummy");when(captcha.validar(any(),any())).thenReturn(true);
        when(usuarios.findHabilitadoByLogin("victima")).thenReturn(Optional.of(new Usuario(1,"Persona","victima","ADMIN","hash-cuenta",1,true,false)));
        when(hasher.verificar("correcta","hash-cuenta")).thenReturn(true);
        var auth=new AutenticarUsuario(usuarios,hasher,new IntentosFake(),captcha,Clock.systemUTC());
        for(int i=0;i<5;i++)assertThrows(ReglaNegocioException.class,()->auth.iniciarSesionDesdeOrigen("victima","incorrecta","a","a","192.0.2.1"));
        assertThrows(ReglaNegocioException.class,()->auth.iniciarSesionDesdeOrigen("victima","correcta","a","a","192.0.2.1"));
        assertEquals("victima",auth.iniciarSesionDesdeOrigen("victima","correcta","a","a","192.0.2.2").username());
    }
    @Test void catalogoDeRolesExigeAdminAntesDeConsultar(){
        var uc=mock(GestionarUsuarioUseCase.class);var c=new RolController(uc);
        for(var rol:RolSistema.values())if(rol!=RolSistema.ADMIN)
            assertThrows(AccesoDenegadoException.class,()->c.listar(new UsuarioSesion(1,"u","Persona",rol,false)));
        verifyNoInteractions(uc);
        c.listar(new UsuarioSesion(1,"admin","Administrador",RolSistema.ADMIN,false));verify(uc).listarRoles();
    }
    @Test void rateLimitPorOrigenSeRecuperaTrasLaVentana() throws Exception {
        var reloj=new Reloj();var filtro=new LimiteSolicitudesPublicasFilter(reloj);
        for(int i=0;i<120;i++)assertEquals(200,solicitar(filtro,"192.0.2.1"));
        assertEquals(429,solicitar(filtro,"192.0.2.1"));assertEquals(200,solicitar(filtro,"192.0.2.2"));
        reloj.ahora=reloj.ahora.plusSeconds(61);assertEquals(200,solicitar(filtro,"192.0.2.1"));
    }
    private int solicitar(LimiteSolicitudesPublicasFilter filtro,String origen) throws Exception {
        var req=new MockHttpServletRequest("POST","/api/auth/login");req.setRemoteAddr(origen);
        var res=new MockHttpServletResponse();filtro.doFilter(req,res,new MockFilterChain());return res.getStatus();
    }
    @Test void origenNoSeDerivaDeUnHeaderProporcionadoPorElCliente(){
        var req=new MockHttpServletRequest();req.setRemoteAddr("192.0.2.1");req.addHeader("X-Forwarded-For","198.51.100.1");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(req));
        try{
            var a=new OrigenIntentoPagoHttpAdapter();String original=a.clave();assertEquals(64,original.length());
            req.removeHeader("X-Forwarded-For");req.addHeader("X-Forwarded-For","198.51.100.2");assertEquals(original,a.clave());
            req.setRemoteAddr("192.0.2.2");assertNotEquals(original,a.clave());
            var otro=new MockHttpServletRequest();otro.setRemoteAddr("192.0.2.1");
            RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(otro));assertNotEquals(original,a.clave());
        }finally{RequestContextHolder.resetRequestAttributes();}
    }
    @Test void loteDeAsistenciaTieneLimiteDeEntradaYRechazaFilasNulas(){
        var fila=new com.sigoc.sigoc_web.modules.personal.infrastructure.controllers.dto.PersonalDtos.FilaAsistenciaRequest(500,"PRESENTE",java.time.LocalTime.of(8,0),null);
        try(var factory=jakarta.validation.Validation.buildDefaultValidatorFactory()){
            var validator=factory.getValidator();
            var maximo=new com.sigoc.sigoc_web.modules.personal.infrastructure.controllers.dto.PersonalDtos.RegistrarAsistenciaLoteRequest(100,java.time.LocalDate.now(),java.util.Collections.nCopies(200,fila));
            var exceso=new com.sigoc.sigoc_web.modules.personal.infrastructure.controllers.dto.PersonalDtos.RegistrarAsistenciaLoteRequest(100,java.time.LocalDate.now(),java.util.Collections.nCopies(201,fila));
            assertTrue(validator.validate(maximo).isEmpty());assertFalse(validator.validate(exceso).isEmpty());
        }
        var uc=new com.sigoc.sigoc_web.modules.personal.application.usecases.GestionarAsistencia(
                mock(com.sigoc.sigoc_web.modules.personal.domain.ports.out.AsistenciaPort.class),
                mock(com.sigoc.sigoc_web.modules.personal.domain.ports.out.EmpleadoPort.class),
                mock(com.sigoc.sigoc_web.modules.obras.api.BloqueoObrasApi.class),Clock.systemUTC());
        var res=new UsuarioSesion(2,"res","Residente",RolSistema.RESIDENTE,false);
        assertThrows(ReglaNegocioException.class,()->uc.registrarLote(res,100,java.time.LocalDate.now(),java.util.Arrays.asList((com.sigoc.sigoc_web.modules.personal.domain.ports.in.GestionarAsistenciaUseCase.FilaAsistencia)null)));
    }
    static final class IntentosFake implements IntentosLoginPort {
        final Map<String,Integer> fallos=new HashMap<>();final Map<String,Instant> bloqueos=new HashMap<>();
        public Optional<Instant> bloqueadoHasta(String k){return Optional.ofNullable(bloqueos.get(k));}
        public int registrarFallo(String k){return fallos.merge(k,1,Integer::sum);}
        public void bloquear(String k,Instant hasta){bloqueos.put(k,hasta);}
        public void reiniciar(String k){fallos.remove(k);bloqueos.remove(k);}
    }
    static final class Reloj extends Clock {
        Instant ahora=Instant.parse("2026-12-03T12:00:00Z");
        public ZoneId getZone(){return ZoneOffset.UTC;}public Clock withZone(ZoneId z){return this;}public Instant instant(){return ahora;}
    }
}
