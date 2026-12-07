package com.sigoc.sigoc_web.modules.obras.domain.ports.out;

import com.sigoc.sigoc_web.modules.obras.domain.models.Partida;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface PartidaPort {
    List<Partida> findAllActivas();

    List<Partida> findActivasByObra(Integer idObra);

    Optional<Partida> findById(Integer idPartida);
    Optional<Partida> findByIdParaActualizar(Integer idPartida);

    BigDecimal sumaPesosActivos(Integer idObra, Integer idPartidaExcluir);

    Partida guardar(Partida partida);

    void desactivar(Integer idPartida);
}
