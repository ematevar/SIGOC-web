package com.sigoc.sigoc_web.modules.cobranza.api;
import com.sigoc.sigoc_web.domain.models.UsuarioSesion;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
/** Puerto de resolución supervisada; el actor debe provenir de una sesión autenticada, sin recapturas. */
public interface RecuperarCapturaUseCase {
    enum ResultadoProveedor { APROBADO, RECHAZADO, DESCONOCIDO }
    record Evidencia(String proveedor,String orden,String captura,BigDecimal monto,String moneda,
            ResultadoProveedor resultado,String referencia,String huellaSha256,byte[] documentoProveedor){
        public Evidencia {documentoProveedor=documentoProveedor==null?null:documentoProveedor.clone();}
        @Override public byte[] documentoProveedor(){return documentoProveedor==null?null:documentoProveedor.clone();}
        @Override public boolean equals(Object o){
            return this==o || (o instanceof Evidencia e && Objects.equals(proveedor,e.proveedor) && Objects.equals(orden,e.orden)
                    && Objects.equals(captura,e.captura) && Objects.equals(monto,e.monto) && Objects.equals(moneda,e.moneda)
                    && resultado==e.resultado && Objects.equals(referencia,e.referencia) && Objects.equals(huellaSha256,e.huellaSha256)
                    && Arrays.equals(documentoProveedor,e.documentoProveedor));
        }
        @Override public int hashCode(){
            return 31*Objects.hash(proveedor,orden,captura,monto,moneda,resultado,referencia,huellaSha256)+Arrays.hashCode(documentoProveedor);
        }
        @Override public String toString(){
            return "Evidencia[proveedor="+proveedor+", orden="+orden+", captura="+captura+", monto="+monto+", moneda="+moneda
                    +", resultado="+resultado+", referencia="+referencia+", huellaSha256="+huellaSha256
                    +", documentoProveedor="+(documentoProveedor==null?"null":documentoProveedor.length+" bytes")+"]";
        }
    }
    record Resolucion(String idTentativa,String estado,long version,Integer idPago) {}
    record Pendiente(String idTentativa,Integer idComprobante,String serieNumero,String proveedor,String orden,
            String estado,long version,BigDecimal totalPen,BigDecimal montoUsd,BigDecimal tipoCambio,LocalDateTime actualizada) {}
    List<Pendiente> pendientes(UsuarioSesion actor);
    Resolucion resolver(UsuarioSesion actor,String idTentativa,long versionEsperada,Evidencia evidencia);
}
