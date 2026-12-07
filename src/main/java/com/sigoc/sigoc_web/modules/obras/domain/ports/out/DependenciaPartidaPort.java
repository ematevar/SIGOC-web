package com.sigoc.sigoc_web.modules.obras.domain.ports.out;

import com.sigoc.sigoc_web.modules.obras.domain.models.PartidaDependencia;

import java.util.List;
import java.util.Optional;

public interface DependenciaPartidaPort {
    List<PartidaDependencia> findActivasByObra(Integer idObra);

    List<PartidaDependencia> findActivasByPartida(Integer idPartida);

    Optional<PartidaDependencia> findById(Integer idDependencia);

    boolean existeActiva(Integer idPartidaOrigen, Integer idPartidaDestino);

    boolean tieneDependenciasActivas(Integer idPartida);

    PartidaDependencia guardar(PartidaDependencia dependencia);

    void desactivar(Integer idDependencia);
}
