package com.sigoc.sigoc_web.read.reportes.api;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Contrato de lectura: null en índices/proyecciones significa que no hay base para estimarlos. */
public record TableroGerencial(LocalDate fechaCorte, LocalDate fechaAbastecimiento, BigDecimal factorCargaSocial,
        Indicadores global, List<Obra> obras, List<Material> materiales, BigDecimal comprasRequeridasHoy) {
    public record Indicadores(BigDecimal presupuesto, BigDecimal pv, BigDecimal ev, BigDecimal ac,
            BigDecimal spi, BigDecimal cpi, BigDecimal eac, BigDecimal variacionTermino,
            Long diasAtraso, boolean provisional) {}
    public record Partida(Integer idPartida, String nombre, BigDecimal peso, LocalDate inicio,
            LocalDate fin, BigDecimal avancePlanificado, BigDecimal avanceReal, boolean critica,
            Indicadores indicadores) {}
    public record Punto(LocalDate fecha, BigDecimal pv, BigDecimal ev, BigDecimal ac) {}
    public record Obra(Integer idObra, String nombre, LocalDate inicio, LocalDate fin,
            Indicadores indicadores, BigDecimal costosSinImputar, BigDecimal pesoSinProgramar,
            long diasImpactoCritico, LocalDate finProyectado, List<Partida> partidas, List<Punto> curva) {}
    public record Material(Integer idMaterial, String nombre, String unidad, BigDecimal stock,
            BigDecimal promedioDiario, BigDecimal diasCobertura, BigDecimal demandaPendiente,
            BigDecimal cantidadComprar, BigDecimal costoUnitario, BigDecimal costoCompra) {}
}
