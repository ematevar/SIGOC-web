package com.sigoc.sigoc_web.modules.finanzas.domain.ports.out;

import com.sigoc.sigoc_web.modules.finanzas.domain.models.Ingreso;

import java.util.List;

public interface IngresoPort {
    List<Ingreso> findAllActivos();

    List<Ingreso> findActivosByObra(Integer idObra);

    Ingreso guardar(Ingreso ingreso);
}
