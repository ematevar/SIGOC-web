package com.sigoc.sigoc_web.modules.cobranza.domain.models;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;
/** Identidad y snapshot durable; las transiciones no recalculan PEN/USD/TC. */
public record TentativaCaptura(String id, Integer idComprobante, Integer idValorizacion, Integer idObra,
        String serieNumero, String proveedor, String idOrdenExterna, BigDecimal totalPen,
        BigDecimal montoUsd, BigDecimal tipoCambio, Estado estado, long version,
        String idCapturaExterna, BigDecimal montoCapturado, String moneda, String motivo,
        Integer idPago, String evidencia, String huellaSha256, Integer idOperador,
        LocalDateTime creada, LocalDateTime actualizada) {
    public enum Estado {
        RESERVADA, DESCONOCIDA, CONFIRMADA, RECHAZO_CONFIRMADO, CONSOLIDADA, RECHAZADA;
        public boolean terminal(){return this==CONSOLIDADA || this==RECHAZADA;}
    }
    public static TentativaCaptura reservar(Integer comprobante,Integer valorizacion,Integer obra,String serie,
            String proveedor,String orden,BigDecimal pen,BigDecimal usd,BigDecimal tc,LocalDateTime ahora){
        return new TentativaCaptura(UUID.randomUUID().toString(),comprobante,valorizacion,obra,serie,
                proveedor,orden,pen,usd,tc,Estado.RESERVADA,0,null,null,null,null,null,null,null,null,ahora,ahora);
    }
    public TentativaCaptura observada(Estado nuevo,String captura,BigDecimal monto,String moneda,String motivo,
            String evidencia,String huella,Integer operador,LocalDateTime ahora){
        if(estado.terminal() || (estado==Estado.CONFIRMADA && nuevo!=Estado.CONFIRMADA)
                || (estado==Estado.RECHAZO_CONFIRMADO && nuevo!=Estado.RECHAZO_CONFIRMADO))
            throw new IllegalStateException("La observacion no puede degradar una tentativa confirmada o finalizada.");
        return new TentativaCaptura(id,idComprobante,idValorizacion,idObra,serieNumero,proveedor,idOrdenExterna,
                totalPen,montoUsd,tipoCambio,nuevo,version+1,captura,monto,moneda,motivo,idPago,
                evidencia!=null?evidencia:this.evidencia,huella!=null?huella:huellaSha256,
                operador!=null?operador:idOperador,creada,ahora);
    }
    public TentativaCaptura finalizada(Integer pago,boolean aprobada,LocalDateTime ahora){
        if(pago==null || pago<=0 || (aprobada?estado!=Estado.CONFIRMADA:estado!=Estado.RECHAZO_CONFIRMADO))
            throw new IllegalStateException("Solo un resultado confirmado con pago registrado puede finalizarse.");
        return new TentativaCaptura(id,idComprobante,idValorizacion,idObra,serieNumero,proveedor,idOrdenExterna,
                totalPen,montoUsd,tipoCambio,aprobada?Estado.CONSOLIDADA:Estado.RECHAZADA,version+1,
                idCapturaExterna,montoCapturado,moneda,motivo,pago,evidencia,huellaSha256,idOperador,creada,ahora);
    }
}
