package com.sigoc.sigoc_web.modules.cobranza.domain.models;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class Pago {
    @lombok.Getter @lombok.Setter
    private String claveOrigen = "INTERNO";

    @lombok.Getter @lombok.Setter
    private Integer idPago;
    @lombok.Getter @lombok.Setter
    private Integer idObra;
    @lombok.Getter @lombok.Setter
    private Integer idValorizacion;
    @lombok.Getter @lombok.Setter
    private Integer idComprobante;
    @lombok.Getter @lombok.Setter
    /** Proyeccion de respuesta; la unica referencia persistida vive en ingreso.id_pago. */
    private Integer idIngresoGenerado;
    @lombok.Getter @lombok.Setter
    private BigDecimal monto;
    @lombok.Getter @lombok.Setter
    private String metodoPago;
    @lombok.Getter @lombok.Setter
    private String codigoOperacion;
    private String pasarela = "PASARELA_SIMULADA";
    @lombok.Getter @lombok.Setter
    private String idOrdenExterna;
    @lombok.Getter @lombok.Setter
    private String idCapturaExterna;
    @lombok.Getter @lombok.Setter
    private BigDecimal montoCobro;
    private String monedaCobro = "PEN";
    @lombok.Getter @lombok.Setter
    private BigDecimal tipoCambio;
    @lombok.Getter @lombok.Setter
    private String marcaTarjeta;
    @lombok.Getter @lombok.Setter
    private String ultimos4;
    @lombok.Getter @lombok.Setter
    private String motivo;
    @lombok.Getter @lombok.Setter
    private LocalDateTime fechaPago;
    @lombok.Getter @lombok.Setter
    private String estado;
    @lombok.Getter @lombok.Setter
    private boolean activo;
    @lombok.Getter @lombok.Setter
    private LocalDateTime fechaBorrado;

    public Pago() {
    }

    public Pago(Integer idPago, Integer idObra, Integer idValorizacion, Integer idComprobante,
                Integer idIngresoGenerado, BigDecimal monto, String metodoPago, String codigoOperacion,
                LocalDateTime fechaPago, String estado, boolean activo, LocalDateTime fechaBorrado) {
        this(idPago, idObra, idValorizacion, idComprobante, idIngresoGenerado, monto, metodoPago,
                codigoOperacion, "PASARELA_SIMULADA", null, null, monto, "PEN", null, null, null, null,
                fechaPago, estado, activo, fechaBorrado);
    }

    public Pago(Integer idPago, Integer idObra, Integer idValorizacion, Integer idComprobante,
                Integer idIngresoGenerado, BigDecimal monto, String metodoPago, String codigoOperacion,
                String pasarela, String idOrdenExterna, String idCapturaExterna, BigDecimal montoCobro,
                String monedaCobro, BigDecimal tipoCambio, String marcaTarjeta, String ultimos4,
                String motivo, LocalDateTime fechaPago, String estado, boolean activo, LocalDateTime fechaBorrado) {
        this.idPago = idPago;
        this.idObra = idObra;
        this.idValorizacion = idValorizacion;
        this.idComprobante = idComprobante;
        this.idIngresoGenerado = idIngresoGenerado;
        this.monto = monto;
        this.metodoPago = metodoPago;
        this.codigoOperacion = codigoOperacion;
        this.pasarela = pasarela != null ? pasarela : "PASARELA_SIMULADA";
        this.idOrdenExterna = idOrdenExterna;
        this.idCapturaExterna = idCapturaExterna;
        this.montoCobro = montoCobro;
        this.monedaCobro = monedaCobro != null ? monedaCobro : "PEN";
        this.tipoCambio = tipoCambio;
        this.marcaTarjeta = marcaTarjeta;
        this.ultimos4 = ultimos4;
        this.motivo = motivo;
        this.fechaPago = fechaPago;
        this.estado = estado;
        this.activo = activo;
        this.fechaBorrado = fechaBorrado;
    }

    public String getPasarela() { return pasarela; }
    public void setPasarela(String pasarela) { this.pasarela = pasarela; }

    public String getMonedaCobro() { return monedaCobro; }
    public void setMonedaCobro(String monedaCobro) { this.monedaCobro = monedaCobro; }

}
