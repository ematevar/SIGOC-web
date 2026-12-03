package com.sigoc.sigoc_web.modules.finanzas.infrastructure.repositories;

import com.sigoc.sigoc_web.modules.finanzas.infrastructure.entities.IngresoEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface IngresoJpaRepository extends JpaRepository<IngresoEntity, Integer> {
    boolean existsByIdObraAndActivoTrue(Integer idObra);


    java.util.Optional<IngresoEntity> findByIdPago(Integer idPago);
    List<IngresoEntity> findByIdPagoIn(java.util.Collection<Integer> pagos);

    List<IngresoEntity> findByActivoTrueOrderByFechaDescIdIngresoDesc();

    List<IngresoEntity> findByIdObraAndActivoTrueOrderByFechaDescIdIngresoDesc(Integer idObra);
}
