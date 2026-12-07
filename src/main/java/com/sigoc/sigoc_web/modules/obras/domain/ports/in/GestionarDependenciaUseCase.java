package com.sigoc.sigoc_web.modules.obras.domain.ports.in;

import com.sigoc.sigoc_web.domain.models.UsuarioSesion;
import com.sigoc.sigoc_web.modules.obras.domain.models.PartidaDependencia;
import com.sigoc.sigoc_web.modules.obras.domain.models.TipoDependencia;
import com.sigoc.sigoc_web.shared.kernel.OperacionSoloLectura;

import java.util.List;

public interface GestionarDependenciaUseCase {

    @OperacionSoloLectura
    List<PartidaDependencia> listarPorObra(UsuarioSesion actor, Integer idObra);

    @OperacionSoloLectura
    List<PartidaDependencia> listarPorPartida(UsuarioSesion actor, Integer idPartida);

    PartidaDependencia crear(UsuarioSesion actor, Integer idObra, Integer idPartidaOrigen,
                             Integer idPartidaDestino, TipoDependencia tipo, Integer desfaseDias);

    void eliminar(UsuarioSesion actor, Integer idDependencia);
}
