package com.sigoc.sigoc_web.modules.cobranza.api;
import com.sigoc.sigoc_web.domain.models.UsuarioSesion;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
/** Comando interno supervisado; no es un endpoint ni vuelve a invocar la captura. */
public interface RecuperarCapturaUseCase {
    enum ResultadoProveedor { APROBADO, RECHAZADO, DESCONOCIDO }
    record Evidencia(String proveedor,String orden,String captura,BigDecimal monto,String moneda,
            ResultadoProveedor resultado,String referencia,String huellaSha256,byte[] documentoProveedor){
        public Evidencia {documentoProveedor=documentoProveedor==null?null:documentoProveedor.clone();}
        @Override public byte[] documentoProveedor(){return documentoProveedor==null?null:documentoProveedor.clone();}
    }
    record Resolucion(String idTentativa,String estado,long version,Integer idPago) {}
    record Pendiente(String idTentativa,Integer idComprobante,String serieNumero,String proveedor,String orden,
            String estado,long version,BigDecimal totalPen,BigDecimal montoUsd,BigDecimal tipoCambio,LocalDateTime actualizada) {}
    List<Pendiente> pendientes(UsuarioSesion actor);
    Resolucion resolver(UsuarioSesion actor,String idTentativa,long versionEsperada,Evidencia evidencia);
}
