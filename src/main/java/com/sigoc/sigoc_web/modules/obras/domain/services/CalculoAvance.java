package com.sigoc.sigoc_web.modules.obras.domain.services;

import com.sigoc.sigoc_web.modules.obras.domain.models.AvancePartida;
import com.sigoc.sigoc_web.modules.obras.domain.models.Partida;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;
import java.util.function.BinaryOperator;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Regla de Obras. Recibe partidas/avances activos seleccionados por el llamador.
 * Actual divide la suma una vez; valorizacion redondea cada aporte a cuatro
 * decimales antes de sumar. La diferencia historica entre propositos es deliberada.
 * Curva S mantiene su ejecucion SQL (suma y division unica), bajo contraste MySQL.
 */
public final class CalculoAvance {
    private static final BigDecimal CIEN = new BigDecimal("100");
    private CalculoAvance() {}

    public static BigDecimal actual(List<Partida> partidas, Map<Integer, BigDecimal> ultimoPorPartida) {
        BigDecimal suma = BigDecimal.ZERO;
        for (Partida p : partidas) {
            suma = suma.add(p.getPesoPresupuestal().multiply(
                    ultimoPorPartida.getOrDefault(p.getIdPartida(), BigDecimal.ZERO)));
        }
        return suma.divide(CIEN, 2, RoundingMode.HALF_UP);
    }

    public static BigDecimal valorizacionACorte(List<Partida> partidas, List<AvancePartida> avances, LocalDate corte) {
        Map<Integer, AvancePartida> ultimos = avances.stream()
                .filter(a -> !a.getFechaReporte().isAfter(corte))
                .collect(Collectors.toMap(AvancePartida::getIdPartida, Function.identity(),
                        BinaryOperator.maxBy(Comparator.comparing(AvancePartida::getFechaReporte)
                                .thenComparing(AvancePartida::getIdAvance, Comparator.nullsFirst(Integer::compareTo)))));
        BigDecimal suma = BigDecimal.ZERO;
        for (Partida p : partidas) {
            AvancePartida a = ultimos.get(p.getIdPartida());
            if (a != null) suma = suma.add(a.getPorcentajeAvance().multiply(p.getPesoPresupuestal())
                    .divide(CIEN, 4, RoundingMode.HALF_UP));
        }
        return suma.setScale(2, RoundingMode.HALF_UP);
    }
}
