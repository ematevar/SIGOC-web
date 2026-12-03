package com.sigoc.sigoc_web.modules.obras.infrastructure.entities;
import com.sigoc.sigoc_web.support.auditoria.api.Auditable;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "obra")
@EntityListeners(AuditoriaEntityListener.class)
public class ObraEntity implements Auditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_obra")
    @lombok.Getter @lombok.Setter
    private Integer idObra;

    @Column(name = "id_cliente")
    @lombok.Getter @lombok.Setter
    private Integer idCliente;

    @Column(name = "nombre", nullable = false, length = 150)
    @lombok.Getter @lombok.Setter
    private String nombre;

    @Column(name = "cliente", nullable = false, length = 150)
    @lombok.Getter @lombok.Setter
    private String cliente;

    @Column(name = "ubicacion", length = 200)
    @lombok.Getter @lombok.Setter
    private String ubicacion;

    @Column(name = "presupuesto_total", nullable = false, precision = 12, scale = 2)
    @lombok.Getter @lombok.Setter
    private BigDecimal presupuestoTotal;

    @Column(name = "fecha_inicio_plan", nullable = false)
    @lombok.Getter @lombok.Setter
    private LocalDate fechaInicioPlan;

    @Column(name = "fecha_fin_plan", nullable = false)
    @lombok.Getter @lombok.Setter
    private LocalDate fechaFinPlan;

    @Column(name = "estado", nullable = false, length = 20)
    private String estado = "Planificada";

    @Column(name = "activo", nullable = false)
    private boolean activo = true;

    @Column(name = "fecha_borrado")
    @lombok.Getter @lombok.Setter
    private LocalDateTime fechaBorrado;

    @Column(name = "id_usuario_registro")
    @lombok.Getter @lombok.Setter
    private Integer idUsuarioRegistro;

    @Column(name = "fecha_registro")
    @lombok.Getter @lombok.Setter
    private LocalDateTime fechaRegistro;

    public ObraEntity() {
    }

    public String getEstado() {
        return estado;
    }

    public void setEstado(String estado) {
        this.estado = estado;
    }

    public boolean isActivo() {
        return activo;
    }

    public void setActivo(boolean activo) {
        this.activo = activo;
    }

}
