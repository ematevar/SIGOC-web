package com.sigoc.sigoc_web.modules.cobranza.infrastructure.entities;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "pago")
public class PagoEntity extends EntidadAuditable {
    @lombok.Getter @lombok.Setter
    @jakarta.persistence.Column(name="clave_origen",nullable=false,length=64)
    private String claveOrigen = "INTERNO";


    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_pago")
    @lombok.Getter @lombok.Setter
    private Integer idPago;

    @Column(name = "id_obra", nullable = false)
    @lombok.Getter @lombok.Setter
    private Integer idObra;

    @Column(name = "id_valorizacion")
    @lombok.Getter @lombok.Setter
    private Integer idValorizacion;

    @Column(name = "id_comprobante")
    @lombok.Getter @lombok.Setter
    private Integer idComprobante;

    @Column(name = "monto", nullable = false, precision = 12, scale = 2)
    @lombok.Getter @lombok.Setter
    private BigDecimal monto;

    @Column(name = "metodo_pago", nullable = false, length = 40)
    @lombok.Getter @lombok.Setter
    private String metodoPago;

    @Column(name = "codigo_operacion", nullable = false, unique = true, length = 50)
    @lombok.Getter @lombok.Setter
    private String codigoOperacion;

    @Column(name = "pasarela", nullable = false, length = 30)
    private String pasarela = "PASARELA_SIMULADA";

    @Column(name = "id_orden_externa", length = 80)
    @lombok.Getter @lombok.Setter
    private String idOrdenExterna;

    @Column(name = "id_captura_externa", unique = true, length = 80)
    @lombok.Getter @lombok.Setter
    private String idCapturaExterna;

    @Column(name = "monto_cobro", precision = 12, scale = 2)
    @lombok.Getter @lombok.Setter
    private BigDecimal montoCobro;

    @Column(name = "moneda_cobro", nullable = false, length = 3)
    private String monedaCobro = "PEN";

    @Column(name = "tipo_cambio", precision = 8, scale = 4)
    @lombok.Getter @lombok.Setter
    private BigDecimal tipoCambio;

    @Column(name = "marca_tarjeta", length = 20)
    @lombok.Getter @lombok.Setter
    private String marcaTarjeta;

    @Column(name = "ultimos4", length = 4)
    @lombok.Getter @lombok.Setter
    private String ultimos4;

    @Column(name = "motivo", length = 255)
    @lombok.Getter @lombok.Setter
    private String motivo;

    @Column(name = "fecha_pago", nullable = false)
    @lombok.Getter @lombok.Setter
    private LocalDateTime fechaPago;

    @Column(name = "estado", nullable = false, length = 25)
    private String estado = "APROBADO";

    @Column(name = "activo", nullable = false)
    private boolean activo = true;

    @Column(name = "fecha_borrado")
    @lombok.Getter @lombok.Setter
    private LocalDateTime fechaBorrado;

    public PagoEntity() {
    }

    public String getPasarela() { return pasarela; }
    public void setPasarela(String pasarela) { this.pasarela = pasarela; }

    public String getMonedaCobro() { return monedaCobro; }
    public void setMonedaCobro(String monedaCobro) { this.monedaCobro = monedaCobro; }

    public String getEstado() { return estado; }
    public void setEstado(String estado) { this.estado = estado; }
    public boolean isActivo() { return activo; }
    public void setActivo(boolean activo) { this.activo = activo; }

}
