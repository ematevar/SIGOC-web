package com.sigoc.sigoc_web.integration.read;
import com.sigoc.sigoc_web.modules.obras.api.spi.ConsultaDependenciasObra;
import com.sigoc.sigoc_web.modules.obras.api.ConsultaMovimientosObrasApi;
import com.sigoc.sigoc_web.modules.personal.api.ConsultaMovimientosPersonalApi;
import com.sigoc.sigoc_web.modules.finanzas.api.ConsultaMovimientosFinanzasApi;
import com.sigoc.sigoc_web.modules.cobranza.api.ConsultaMovimientosCobranzaApi;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
/** Compone contratos de propietarios; no conoce sus tablas, entidades ni repositorios. */
@Repository
@Transactional(readOnly=true)
public class ConsultaDependenciasObraPorModulosAdapter implements ConsultaDependenciasObra {
    private final ConsultaMovimientosObrasApi obras;
    private final ConsultaMovimientosPersonalApi personal;
    private final ConsultaMovimientosFinanzasApi finanzas;
    private final ConsultaMovimientosCobranzaApi cobranza;
    public ConsultaDependenciasObraPorModulosAdapter(ConsultaMovimientosObrasApi obras, ConsultaMovimientosPersonalApi personal,
            ConsultaMovimientosFinanzasApi finanzas, ConsultaMovimientosCobranzaApi cobranza) {
        this.obras=obras; this.personal=personal; this.finanzas=finanzas; this.cobranza=cobranza;
    }
    @Override public boolean tieneMovimientos(Integer idObra) {
        return idObra!=null && (obras.tieneMovimientos(idObra) || personal.tieneMovimientos(idObra)
            || finanzas.tieneMovimientos(idObra) || cobranza.tieneMovimientos(idObra));
    }
}
