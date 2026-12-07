package com.sigoc.sigoc_web.modules.obras.api;

import java.time.LocalDate;
import java.util.List;

public record ProyeccionCronograma(
        Integer idObra,
        LocalDate fechaFinPlan,
        LocalDate fechaFinProyectada,
        long diasImpacto,
        List<Partida> partidas,
        List<Dependencia> dependencias
) {
    public ProyeccionCronograma(Integer idObra, LocalDate fechaFinPlan, LocalDate fechaFinProyectada,
                                long diasImpacto, List<Partida> partidas) {
        this(idObra, fechaFinPlan, fechaFinProyectada, diasImpacto, partidas, List.of());
    }

    public record Partida(
            Integer idPartida,
            boolean critica,
            long diasImpacto,
            long holguraDias,
            LocalDate inicioTemprano,
            LocalDate finTemprano,
            LocalDate inicioTardio,
            LocalDate finTardio,
            boolean conflictoPrecedencia
    ) {
        public Partida(Integer idPartida, boolean critica, long diasImpacto) {
            this(idPartida, critica, diasImpacto, 0L, null, null, null, null, false);
        }
    }

    public record Dependencia(
            Integer idDependencia,
            Integer idPartidaOrigen,
            Integer idPartidaDestino,
            String tipo,
            int desfaseDias
    ) {
    }
}
