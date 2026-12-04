package com.sigoc.sigoc_web.modules.personal.application.usecases;
import com.sigoc.sigoc_web.domain.models.UsuarioSesion;
import com.sigoc.sigoc_web.modules.obras.api.ConsultaObrasApi;
import com.sigoc.sigoc_web.modules.personal.domain.ports.in.TerminalAsistenciaUseCase;
import com.sigoc.sigoc_web.shared.kernel.exceptions.ReglaNegocioException;
import com.sigoc.sigoc_web.support.autorizacion.api.PoliticaAcceso;
import com.sigoc.sigoc_web.support.auditoria.api.AuditoriaEvento;
import com.sigoc.sigoc_web.support.auditoria.api.AuditoriaEventoPort;
import java.time.Clock;

public class AutorizarTerminalAsistencia implements TerminalAsistenciaUseCase {
    private final ConsultaObrasApi obras;
    private final AuditoriaEventoPort auditoria;
    private final Clock clock;
    public AutorizarTerminalAsistencia(ConsultaObrasApi obras, AuditoriaEventoPort auditoria, Clock clock) {
        this.obras=obras; this.auditoria=auditoria; this.clock=clock;
    }
    public TerminalAutorizado autorizar(UsuarioSesion actor, Integer idObra) {
        PoliticaAcceso.verificar(actor, PoliticaAcceso.Permiso.MARCAR_ASISTENCIA_FACIAL);
        if(idObra==null || idObra<=0) throw new ReglaNegocioException("Selecciona una obra activa.");
        var obra=obras.findById(idObra).filter(o->o.isOperable()).orElseThrow(()->new ReglaNegocioException("La obra no está operable."));
        auditar(actor,idObra,"TERMINAL_ASISTENCIA_HABILITADO");
        return new TerminalAutorizado(idObra,obra.getNombre());
    }
    public void cerrar(UsuarioSesion actor, Integer idObra) {
        PoliticaAcceso.verificar(actor, PoliticaAcceso.Permiso.MARCAR_ASISTENCIA_FACIAL);
        auditar(actor,idObra,"TERMINAL_ASISTENCIA_CERRADO");
    }
    private void auditar(UsuarioSesion actor,Integer idObra,String accion) {
        auditoria.registrar(AuditoriaEvento.crear(clock,actor,accion,"terminal_asistencia","obra:"+idObra,"EXITO","Sesión restringida al punto de marcación"));
    }
}
