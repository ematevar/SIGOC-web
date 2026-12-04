package com.sigoc.sigoc_web.modules.obras.infrastructure.adapters;
import com.sigoc.sigoc_web.modules.obras.api.ConsultaMovimientosObrasApi;
import com.sigoc.sigoc_web.modules.obras.infrastructure.repositories.PartidaJpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
@Repository
@Transactional(readOnly=true)
public class MovimientosObraDeObrasJpaAdapter implements ConsultaMovimientosObrasApi {
    private final PartidaJpaRepository partidas;
    public MovimientosObraDeObrasJpaAdapter(PartidaJpaRepository partidas) {
        this.partidas=partidas;
    }
    @Override public boolean tieneMovimientos(Integer idObra) { return idObra!=null && (partidas.existsByIdObraAndActivoTrue(idObra)); }
}
