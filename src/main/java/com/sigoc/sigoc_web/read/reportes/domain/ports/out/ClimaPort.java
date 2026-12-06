package com.sigoc.sigoc_web.read.reportes.domain.ports.out;

import java.util.Optional;
import java.time.Duration;

public interface ClimaPort {

    /** Días con lluvia pronosticados para los próximos 7 días, si la ciudad se puede ubicar. */
    Optional<Pronostico> lluviaProximaSemana(String ubicacion, Duration tiempoMaximo);

    default Optional<Pronostico> lluviaProximaSemana(String ubicacion) {
        return lluviaProximaSemana(ubicacion, Duration.ofSeconds(5));
    }

    record Pronostico(String lugar, int diasConLluvia) {
    }
}
