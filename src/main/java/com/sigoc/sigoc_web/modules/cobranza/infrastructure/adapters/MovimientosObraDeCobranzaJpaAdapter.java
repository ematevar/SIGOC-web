package com.sigoc.sigoc_web.modules.cobranza.infrastructure.adapters;
import com.sigoc.sigoc_web.modules.cobranza.api.ConsultaMovimientosCobranzaApi;
import com.sigoc.sigoc_web.modules.cobranza.infrastructure.repositories.ValorizacionJpaRepository;
import com.sigoc.sigoc_web.modules.cobranza.infrastructure.repositories.PagoJpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
@Repository
@Transactional(readOnly=true)
public class MovimientosObraDeCobranzaJpaAdapter implements ConsultaMovimientosCobranzaApi {
    private final ValorizacionJpaRepository valorizaciones;
    private final PagoJpaRepository pagos;
    public MovimientosObraDeCobranzaJpaAdapter(ValorizacionJpaRepository valorizaciones, PagoJpaRepository pagos) {
        this.valorizaciones=valorizaciones;
        this.pagos=pagos;
    }
    @Override public boolean tieneMovimientos(Integer idObra) { return idObra!=null && (valorizaciones.existsByIdObraAndActivoTrue(idObra) || pagos.existsByIdObraAndActivoTrue(idObra)); }
}
