package com.sigoc.sigoc_web.modules.abastecimiento.infrastructure.repositories;

import com.sigoc.sigoc_web.modules.abastecimiento.infrastructure.entities.DetalleCompraEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface DetalleCompraJpaRepository extends JpaRepository<DetalleCompraEntity, Integer> {
}
