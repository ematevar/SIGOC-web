package com.sigoc.sigoc_web.read.reportes.domain.ports.out;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record DatosEvm(List<Obra> obras, List<Partida> partidas, List<Avance> avances, List<Costo> costos) {
    public record Obra(int id, String nombre, BigDecimal presupuesto, LocalDate inicio, LocalDate fin) {}
    public record Partida(int id, int obra, String nombre, BigDecimal peso, LocalDate inicio, LocalDate fin, boolean critica) {}
    public record Avance(int id, int partida, LocalDate fecha, BigDecimal porcentaje) {}
    public record Costo(int obra, Integer partida, LocalDate fecha, String tipo, BigDecimal monto) {}
}
