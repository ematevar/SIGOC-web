package com.sigoc.sigoc_web.shared.kernel;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/** Proyección simple para partidas marcadas críticas (no constituye un motor CPM). */
public final class ProyeccionPlazo {
    private ProyeccionPlazo() {}
    public static long dias(LocalDate inicio, LocalDate fin, LocalDate corte,
                            BigDecimal porcentaje, LocalDate ultimoReporte) {
        if (inicio == null || fin == null || corte.isBefore(inicio)) return 0;
        if (porcentaje.compareTo(new BigDecimal("100")) >= 0)
            return ultimoReporte == null ? 0 : Math.max(0,ChronoUnit.DAYS.between(fin,ultimoReporte));
        long duracion = ChronoUnit.DAYS.between(inicio,fin) + 1;
        long transcurrido = ChronoUnit.DAYS.between(inicio,corte) + 1;
        long restante = porcentaje.signum() == 0 ? duracion
                : Math.max(1,(long)Math.ceil(transcurrido * (100.0-porcentaje.doubleValue()) / porcentaje.doubleValue()));
        return Math.max(0,ChronoUnit.DAYS.between(fin,corte.plusDays(restante)));
    }
}
