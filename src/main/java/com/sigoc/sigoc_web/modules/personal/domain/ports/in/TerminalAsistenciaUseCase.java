package com.sigoc.sigoc_web.modules.personal.domain.ports.in;
import com.sigoc.sigoc_web.domain.models.UsuarioSesion;
/** Habilitación supervisada del punto de marcación, sin permisos administrativos para el trabajador. */
public interface TerminalAsistenciaUseCase {
    TerminalAutorizado autorizar(UsuarioSesion actor, Integer idObra);
    void cerrar(UsuarioSesion actor, Integer idObra);
    record TerminalAutorizado(Integer idObra, String nombreObra) {}
}
