package com.sigoc.sigoc_web.support.auditoria.domain.ports.in;

import com.sigoc.sigoc_web.shared.kernel.OperacionSoloLectura;
import com.sigoc.sigoc_web.support.auditoria.api.AuditoriaEvento;
import com.sigoc.sigoc_web.domain.models.UsuarioSesion;

import java.util.List;

/**
 * CU-25: Consultar bitácora de auditoría inmutable (solo lectura para GERENTE).
 */
public interface ConsultarAuditoriaUseCase {
    @OperacionSoloLectura
    List<AuditoriaEvento> ejecutar(UsuarioSesion actor, String accion, Integer limite);
}
