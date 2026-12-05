package com.sigoc.sigoc_web.read.reportes.domain.ports.out;

import java.util.Optional;

public interface ClimaPort {

    /** Días con lluvia pronosticados para los próximos 7 días, si la ciudad se puede ubicar. */
    Optional<Pronostico> lluviaProximaSemana(String ubicacion);

    record Pronostico(String lugar, int diasConLluvia) {
    }
}
