package com.sigoc.sigoc_web.modules.obras.domain.ports.out;
import com.sigoc.sigoc_web.modules.obras.domain.models.Obra;
import java.util.Optional;

public interface BloqueoObraPort extends ConsultaObraPort {
    /** Requiere TX de escritura y conserva el lock hasta commit/rollback. */
    Optional<Obra> findByIdParaActualizar(Integer idObra);
}
