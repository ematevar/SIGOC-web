package com.sigoc.sigoc_web.read.reportes.domain.ports.out;

import java.time.LocalDate;

public interface ControlGerencialQueryPort {
    DatosEvm consultarEvm(int idObra, LocalDate corte);
    java.util.List<DatosCobertura> consultarCobertura(int idObra, LocalDate corte);
}
