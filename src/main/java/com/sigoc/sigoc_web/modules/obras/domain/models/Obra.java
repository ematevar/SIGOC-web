package com.sigoc.sigoc_web.modules.obras.domain.models;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public class Obra {
    @lombok.Getter @lombok.Setter
    private Integer idObra;
    @lombok.Getter @lombok.Setter
    private Integer idCliente;
    @lombok.Getter @lombok.Setter
    private String nombre;
    /** Nombre registrado al ultimo guardado de la obra (ADR-05).
     * No se sincroniza al renombrar Cliente ni es una instantanea legal al emitir.
     * La propiedad JSON y el contrato de persistencia siguen llamandose cliente.
     */
    @lombok.Getter @lombok.Setter
    private String cliente;
    @lombok.Getter @lombok.Setter
    private String ubicacion;
    @lombok.Getter @lombok.Setter
    private BigDecimal presupuestoTotal;
    @lombok.Getter @lombok.Setter
    private LocalDate fechaInicioPlan;
    @lombok.Getter @lombok.Setter
    private LocalDate fechaFinPlan;
    @lombok.Getter @lombok.Setter
    private String estado;
    @lombok.Getter @lombok.Setter
    private boolean activo;
    @lombok.Getter @lombok.Setter
    private LocalDateTime fechaBorrado;

    public Obra() {
    }
    public Obra(Integer idObra, String nombre, String cliente, String ubicacion, BigDecimal presupuestoTotal, LocalDate fechaInicioPlan, LocalDate fechaFinPlan, String estado, boolean activo, LocalDateTime fechaBorrado) {
        this(idObra, null, nombre, cliente, ubicacion, presupuestoTotal, fechaInicioPlan, fechaFinPlan, estado, activo, fechaBorrado);
    }

    public Obra(Integer idObra, Integer idCliente, String nombre, String cliente, String ubicacion,
                BigDecimal presupuestoTotal, LocalDate fechaInicioPlan, LocalDate fechaFinPlan,
                String estado, boolean activo, LocalDateTime fechaBorrado) {
        this.idObra = idObra;
        this.idCliente = idCliente;
        this.nombre = nombre;
        this.cliente = cliente;
        this.ubicacion = ubicacion;
        this.presupuestoTotal = presupuestoTotal;
        this.fechaInicioPlan = fechaInicioPlan;
        this.fechaFinPlan = fechaFinPlan;
        this.estado = estado;
        this.activo = activo;
        this.fechaBorrado = fechaBorrado;
    }

    /**
     * Una obra es operable para partidas y movimientos si está activa y no fue Finalizada/Cerrada/Inactiva.
     */
    public boolean isOperable() {
        if (!activo) {
            return false;
        }
        if (estado == null) {
            return true;
        }
        String e = estado.trim();
        return !e.equalsIgnoreCase("Finalizada")
                && !e.equalsIgnoreCase("Inactiva")
                && !e.equalsIgnoreCase("Cerrada");
    }
}
