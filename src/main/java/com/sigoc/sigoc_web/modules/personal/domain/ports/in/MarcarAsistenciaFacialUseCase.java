package com.sigoc.sigoc_web.modules.personal.domain.ports.in;

import com.sigoc.sigoc_web.domain.models.UsuarioSesion;
import com.sigoc.sigoc_web.modules.personal.domain.models.CapturaFacial;
import com.sigoc.sigoc_web.modules.personal.domain.models.ResultadoMarcacionFacial;
import com.sigoc.sigoc_web.modules.personal.domain.models.RetoVida;
import com.sigoc.sigoc_web.modules.personal.domain.models.TipoMarcacion;

import java.util.List;

public interface MarcarAsistenciaFacialUseCase {

    RetoVida emitirReto(UsuarioSesion actor);

    /** @param idEmpleadoConfirmado null para identificar 1:N; informado para verificar 1:1 */
    ResultadoMarcacionFacial marcar(UsuarioSesion actor, String idReto, Integer idObra, TipoMarcacion tipo,
                                    List<CapturaFacial> capturas, Integer idEmpleadoConfirmado);
}
