package com.sigoc.sigoc_web.modules.personal.domain.ports.out;

import com.sigoc.sigoc_web.modules.personal.domain.models.PlantillaFacial;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface PlantillaFacialPort {

    Optional<PlantillaFacial> findActivaByEmpleado(Integer idEmpleado);

    List<PlantillaFacial> findAllActivas();

    PlantillaFacial guardar(PlantillaFacial plantilla);

    /** Baja lógica que además elimina el vector almacenado. */
    void desactivarPorEmpleado(Integer idEmpleado, LocalDateTime fechaBorrado);
}
