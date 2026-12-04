package com.sigoc.sigoc_web.modules.personal.infrastructure.repositories;

import com.sigoc.sigoc_web.modules.personal.infrastructure.entities.PlantillaFacialEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PlantillaFacialJpaRepository extends JpaRepository<PlantillaFacialEntity, Integer> {

    List<PlantillaFacialEntity> findByActivoTrueOrderByIdEmpleado();

    List<PlantillaFacialEntity> findByIdEmpleadoAndActivoTrue(Integer idEmpleado);
}
