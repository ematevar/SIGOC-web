package com.sigoc.sigoc_web.modules.cobranza.domain.ports.out;

import com.sigoc.sigoc_web.modules.cobranza.domain.models.Valorizacion;

import java.util.List;
import java.util.Optional;

public interface ValorizacionPort {
    List<Valorizacion> findAllActivas();

    List<Valorizacion> findActivasByObra(Integer idObra);

    Optional<Valorizacion> findById(Integer idValorizacion);

    /** Requiere TX de escritura; retiene exclusion pesimista de la fila hasta commit/rollback. */
    Optional<Valorizacion> findByIdParaActualizar(Integer idValorizacion);

    Valorizacion guardar(Valorizacion valorizacion);
}
