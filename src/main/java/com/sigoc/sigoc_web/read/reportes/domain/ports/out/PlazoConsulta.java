package com.sigoc.sigoc_web.read.reportes.domain.ports.out;

import java.time.Duration;
import java.util.function.LongSupplier;

/** Presupuesto monotónico compartido por las llamadas externas de una consulta. */
public final class PlazoConsulta {
    private final LongSupplier nanosegundos;
    private final long inicio;
    private final long limite;

    public PlazoConsulta(Duration limite) {
        this(limite, System::nanoTime);
    }

    public PlazoConsulta(Duration limite, LongSupplier nanosegundos) {
        if (limite.isNegative() || limite.isZero()) throw new IllegalArgumentException("El plazo debe ser positivo");
        this.nanosegundos = nanosegundos;
        this.inicio = nanosegundos.getAsLong();
        this.limite = limite.toNanos();
    }

    public Duration restante() {
        return Duration.ofNanos(Math.max(0, limite - (nanosegundos.getAsLong() - inicio)));
    }
}
