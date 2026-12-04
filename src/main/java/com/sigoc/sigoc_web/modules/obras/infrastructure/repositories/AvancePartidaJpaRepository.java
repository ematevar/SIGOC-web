package com.sigoc.sigoc_web.modules.obras.infrastructure.repositories;

import com.sigoc.sigoc_web.modules.obras.infrastructure.entities.AvancePartidaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AvancePartidaJpaRepository extends JpaRepository<AvancePartidaEntity, Integer> {
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from AvancePartidaEntity a where a.idPartida=:idPartida and a.activo=true order by a.fechaReporte desc,a.idAvance desc")
    List<AvancePartidaEntity> findUltimosParaActualizar(Integer idPartida, org.springframework.data.domain.Pageable limite);


    @Query("select a from AvancePartidaEntity a, PartidaEntity p, ObraEntity o where a.idPartida=p.idPartida and p.idObra=o.idObra and a.activo=true and p.activo=true and o.activo=true order by a.fechaReporte desc,a.idAvance desc")
    List<AvancePartidaEntity> findByActivoTrueOrderByFechaReporteDescIdAvanceDesc();

    @Query("select a from AvancePartidaEntity a, PartidaEntity p, ObraEntity o where a.idPartida=p.idPartida and p.idObra=o.idObra and a.activo=true and p.activo=true and o.activo=true and a.idPartida=:idPartida order by a.fechaReporte desc,a.idAvance desc")
    List<AvancePartidaEntity> findByIdPartidaAndActivoTrueOrderByFechaReporteDescIdAvanceDesc(Integer idPartida);

    Optional<AvancePartidaEntity> findTopByIdPartidaAndActivoTrueOrderByFechaReporteDescIdAvanceDesc(Integer idPartida);

    @Query("select a from AvancePartidaEntity a, PartidaEntity p, ObraEntity o "
            + "where a.idPartida = p.idPartida and p.idObra=o.idObra and o.activo=true and p.idObra = :idObra and a.activo = true and p.activo = true "
            + "order by a.fechaReporte desc, a.idAvance desc")
    List<AvancePartidaEntity> findActivosByObra(Integer idObra);
}
