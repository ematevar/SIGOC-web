package com.sigoc.sigoc_web.modules.finanzas.infrastructure.repositories;

import com.sigoc.sigoc_web.modules.finanzas.infrastructure.entities.EgresoEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface EgresoJpaRepository extends JpaRepository<EgresoEntity, Integer> {
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select e from EgresoEntity e where e.idEgreso=:id")
    java.util.Optional<EgresoEntity> bloquear(Integer id);
    boolean existsByIdObraAndActivoTrue(Integer idObra);


    List<EgresoEntity> findByActivoTrueOrderByFechaDescIdEgresoDesc();

    List<EgresoEntity> findByIdObraAndActivoTrueOrderByFechaDescIdEgresoDesc(Integer idObra);
}
