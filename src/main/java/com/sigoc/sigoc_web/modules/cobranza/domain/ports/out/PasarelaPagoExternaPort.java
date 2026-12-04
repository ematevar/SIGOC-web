package com.sigoc.sigoc_web.modules.cobranza.domain.ports.out;

import java.math.BigDecimal;

/**
 * Puerto de salida agnóstico al proveedor para pasarelas de pago externas (CU-20, QA-08).
 */
public interface PasarelaPagoExternaPort {

    boolean estaHabilitada();

    String nombreProveedor();

    OrdenExterna crearOrden(BigDecimal monto, String moneda, String referenciaComprobante,
                            String descripcion, String returnUrl, String cancelUrl);

    /** Debe probar el vínculo antes de reservar el comprobante o capturar. */
    void verificarVinculoOrden(String idOrdenExterna, String referencia, BigDecimal montoUsd);

    ResultadoCaptura capturarOrden(String idOrdenExterna);

    record OrdenExterna(String idOrdenExterna, String estado, String approvalUrl) {
    }

    enum Resultado { APROBADO, RECHAZADO, DESCONOCIDO }
    record ResultadoCaptura(boolean aprobado, String idCapturaExterna,
                            BigDecimal montoCapturado, String moneda, String motivo, Resultado resultado) {
        public ResultadoCaptura {
            java.util.Objects.requireNonNull(resultado,"resultado");
            if(aprobado != (resultado==Resultado.APROBADO)) throw new IllegalArgumentException("Resultado de captura inconsistente.");
        }
        /** Compatibilidad de proveedores/dobles que ya declaran un resultado definitivo. */
        public ResultadoCaptura(boolean aprobado,String captura,BigDecimal monto,String moneda,String motivo){
            this(aprobado,captura,monto,moneda,motivo,aprobado?Resultado.APROBADO:Resultado.RECHAZADO);
        }
        public static ResultadoCaptura desconocido(String motivo){
            return new ResultadoCaptura(false,null,null,null,motivo,Resultado.DESCONOCIDO);
        }
    }
}
