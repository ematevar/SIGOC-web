package com.sigoc.sigoc_web.modules.personal.infrastructure.adapters;
import com.sigoc.sigoc_web.modules.personal.api.ConsultaMovimientosPersonalApi;
import com.sigoc.sigoc_web.modules.personal.infrastructure.repositories.AsistenciaJpaRepository;
import com.sigoc.sigoc_web.modules.personal.infrastructure.repositories.CierrePlanillaJpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
@Repository
@Transactional(readOnly=true)
public class MovimientosObraDePersonalJpaAdapter implements ConsultaMovimientosPersonalApi {
    private final AsistenciaJpaRepository asistencias;
    private final CierrePlanillaJpaRepository cierres;
    public MovimientosObraDePersonalJpaAdapter(AsistenciaJpaRepository asistencias, CierrePlanillaJpaRepository cierres) {
        this.asistencias=asistencias;
        this.cierres=cierres;
    }
    @Override public boolean tieneMovimientos(Integer idObra) { return idObra!=null && (asistencias.existsByIdObraAndActivoTrue(idObra) || cierres.existsByIdObraAndActivoTrue(idObra)); }
}
