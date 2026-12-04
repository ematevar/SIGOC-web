package com.sigoc.sigoc_web.modules.finanzas.infrastructure.adapters;
import com.sigoc.sigoc_web.modules.finanzas.api.ConsultaMovimientosFinanzasApi;
import com.sigoc.sigoc_web.modules.finanzas.infrastructure.repositories.IngresoJpaRepository;
import com.sigoc.sigoc_web.modules.finanzas.infrastructure.repositories.EgresoJpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
@Repository
@Transactional(readOnly=true)
public class MovimientosObraDeFinanzasJpaAdapter implements ConsultaMovimientosFinanzasApi {
    private final IngresoJpaRepository ingresos;
    private final EgresoJpaRepository egresos;
    public MovimientosObraDeFinanzasJpaAdapter(IngresoJpaRepository ingresos, EgresoJpaRepository egresos) {
        this.ingresos=ingresos;
        this.egresos=egresos;
    }
    @Override public boolean tieneMovimientos(Integer idObra) { return idObra!=null && (ingresos.existsByIdObraAndActivoTrue(idObra) || egresos.existsByIdObraAndActivoTrue(idObra)); }
}
