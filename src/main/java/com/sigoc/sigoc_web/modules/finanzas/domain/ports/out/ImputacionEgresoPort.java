package com.sigoc.sigoc_web.modules.finanzas.domain.ports.out;
import com.sigoc.sigoc_web.modules.finanzas.domain.models.Egreso;
import java.util.Optional;
public interface ImputacionEgresoPort {
    Optional<Egreso> bloquear(Integer idEgreso);
    Egreso imputar(Integer idEgreso, Integer idPartida);
}
