package com.sigoc.sigoc_web.modules.obras.infrastructure.repositories;

import com.sigoc.sigoc_web.modules.obras.infrastructure.entities.PartidaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;

@Repository
public interface PartidaJpaRepository extends JpaRepository<PartidaEntity, Integer> {
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select p from PartidaEntity p where p.idObra=:idObra and p.activo=true order by p.idPartida")
    List<PartidaEntity> findActivasParaActualizar(Integer idObra);

    boolean existsByIdObraAndActivoTrue(Integer idObra);


    List<PartidaEntity> findByActivoTrueOrderByIdPartidaDesc();

    List<PartidaEntity> findByIdObraAndActivoTrueOrderByIdPartidaDesc(Integer idObra);

    @Query("select coalesce(sum(p.pesoPresupuestal), 0) from PartidaEntity p "
            + "where p.idObra = :idObra and p.activo = true "
            + "and (:idExcluir is null or p.idPartida <> :idExcluir)")
    BigDecimal sumaPesosActivos(Integer idObra, Integer idExcluir);
}
