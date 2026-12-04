package com.sigoc.sigoc_web.support.auditoria.infrastructure.repositories;

import com.sigoc.sigoc_web.support.auditoria.infrastructure.entities.AuditoriaEventoEntity;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.Repository;

import java.util.List;

public interface AuditoriaEventoJpaRepository extends Repository<AuditoriaEventoEntity, Long> {
    <S extends AuditoriaEventoEntity> S save(S evento);
    List<AuditoriaEventoEntity> findAllByOrderByFechaHoraDescIdEventoDesc(Pageable pageable);

    List<AuditoriaEventoEntity> findByAccionOrderByFechaHoraDescIdEventoDesc(String accion, Pageable pageable);
}
