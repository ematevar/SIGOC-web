package com.sigoc.sigoc_web.modules.cobranza.domain.services;
import com.sigoc.sigoc_web.modules.cobranza.domain.models.TipoCambio;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.TipoCambioPort;
import java.math.BigDecimal;
import java.math.RoundingMode;
/** Regla cambiaria del cobro; mantiene el fallback y la escala monetaria actuales. */
public final class CotizacionCobro {
    public static final BigDecimal POR_DEFECTO=new BigDecimal("3.7500");
    private CotizacionCobro(){}
    public static BigDecimal valor(TipoCambioPort puerto){
        if(puerto==null)return POR_DEFECTO;
        return puerto.findByPar("USD","PEN").map(TipoCambio::getValor)
                .filter(v->v!=null && v.compareTo(BigDecimal.ZERO)>0).orElse(POR_DEFECTO);
    }
    public static BigDecimal aUsd(BigDecimal pen,BigDecimal tipoCambio){
        return pen.divide(tipoCambio,2,RoundingMode.HALF_UP);
    }
}
