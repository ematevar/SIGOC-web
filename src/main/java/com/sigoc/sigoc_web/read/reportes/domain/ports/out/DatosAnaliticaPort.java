package com.sigoc.sigoc_web.read.reportes.domain.ports.out;

import java.time.LocalDate;
import java.util.List;

/** Lecturas para los reportes inteligentes. */
public interface DatosAnaliticaPort {

    List<AvanceObra> obrasEnCurso(LocalDate hoy);

    /** Un registro por consumo; los materiales sin consumo aparecen una vez con fecha nula. */
    List<ConsumoStock> consumosPorMaterial(LocalDate desde, LocalDate hasta);

    List<Compra> compras(LocalDate desde, LocalDate hasta);

    List<Consumo> consumos(LocalDate desde, LocalDate hasta);

    List<Movimiento> movimientosCaja(LocalDate desde, LocalDate hasta);

    List<Persona> personal(LocalDate desde, LocalDate hasta);

    /** Una fila por trabajador y partida, sin sumar unidades ni tareas distintas. */
    List<ProduccionPersona> produccionPersonal(LocalDate desde, LocalDate hasta);

    /** @param asistencia fracción de asistencias válidas, o nulo si no hay registros */
    record AvanceObra(int idObra, String nombre, String ubicacion, LocalDate inicio, LocalDate fin,
                      double avancePct, Double asistencia, double avancePlanificadoPct, boolean planCompleto) {
    }

    record ConsumoStock(int idMaterial, String material, String unidad, double stock, double stockMinimo,
                        LocalDate fecha, double cantidad) {
    }

    record Compra(int idDetalle, String comprobante, LocalDate fecha, int idMaterial, String material,
                  double cantidad, double precio) {
    }

    record Consumo(int idConsumo, LocalDate fecha, int idMaterial, String material, double cantidad, String obra) {
    }

    record Movimiento(boolean ingreso, LocalDate fecha, double monto) {
    }

    record Persona(int idEmpleado, String nombre, String cargo, int registros, int asistencias) {
    }

    record ProduccionPersona(int idEmpleado, int idPartida, String partida, String unidad,
                             double cantidad, int dias) {
    }
}
