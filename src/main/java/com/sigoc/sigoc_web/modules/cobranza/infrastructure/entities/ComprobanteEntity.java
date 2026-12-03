package com.sigoc.sigoc_web.modules.cobranza.infrastructure.entities;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "comprobante")
public class ComprobanteEntity extends EntidadAuditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_comprobante")
    @lombok.Getter @lombok.Setter
    private Integer idComprobante;

    @Column(name = "id_valorizacion", nullable = false, unique = true)
    @lombok.Getter @lombok.Setter
    private Integer idValorizacion;

    @Column(name = "tipo_comprobante", nullable = false, length = 30)
    @lombok.Getter @lombok.Setter
    private String tipoComprobante;

    @Column(name = "serie", nullable = false, length = 10)
    private String serie = "CV01";

    @Column(name = "numero", nullable = false)
    private Integer numero = 1;

    @Column(name = "serie_numero", nullable = false, unique = true, length = 25)
    @lombok.Getter @lombok.Setter
    private String serieNumero;

    @Column(name = "fecha_emision", nullable = false)
    @lombok.Getter @lombok.Setter
    private LocalDate fechaEmision;

    @Column(name = "subtotal", nullable = false, precision = 12, scale = 2)
    @lombok.Getter @lombok.Setter
    private BigDecimal subtotal;

    @Column(name = "igv", nullable = false, precision = 12, scale = 2)
    @lombok.Getter @lombok.Setter
    private BigDecimal igv;

    @Column(name = "total", nullable = false, precision = 12, scale = 2)
    @lombok.Getter @lombok.Setter
    private BigDecimal total;

    @Column(name = "codigo_pago", unique = true, length = 64)
    @lombok.Getter @lombok.Setter
    private String codigoPago;

    @Column(name = "vence_el")
    @lombok.Getter @lombok.Setter
    private LocalDateTime venceEl;

    @Column(name = "estado", nullable = false, length = 25)
    private String estado = "EMITIDO";

    @Column(name = "activo", nullable = false)
    private boolean activo = true;

    @Column(name = "fecha_borrado")
    @lombok.Getter @lombok.Setter
    private LocalDateTime fechaBorrado;

    public ComprobanteEntity() {
    }

    public String getSerie() { return serie; }
    public void setSerie(String serie) { this.serie = serie; }
    public Integer getNumero() { return numero; }
    public void setNumero(Integer numero) { this.numero = numero; }

    public String getEstado() { return estado; }
    public void setEstado(String estado) { this.estado = estado; }
    public boolean isActivo() { return activo; }
    public void setActivo(boolean activo) { this.activo = activo; }

}
