package com.sigoc.sigoc_web.modules.obras.infrastructure.repositories;

import com.sigoc.sigoc_web.modules.obras.infrastructure.entities.PartidaDependenciaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PartidaDependenciaJpaRepository extends JpaRepository<PartidaDependenciaEntity, Integer> {

    List<PartidaDependenciaEntity> findByIdObraAndActivoTrueOrderByIdDependenciaAsc(Integer idObra);

    @Query("SELECT d FROM PartidaDependenciaEntity d WHERE d.activo = true AND (d.idPartidaOrigen = :idPartida OR d.idPartidaDestino = :idPartida) ORDER BY d.idDependencia ASC")
    List<PartidaDependenciaEntity> findActivasByPartida(@Param("idPartida") Integer idPartida);

    boolean existsByIdPartidaOrigenAndIdPartidaDestinoAndActivoTrue(Integer idPartidaOrigen, Integer idPartidaDestino);

    @Query("SELECT COUNT(d) > 0 FROM PartidaDependenciaEntity d WHERE d.activo = true AND (d.idPartidaOrigen = :idPartida OR d.idPartidaDestino = :idPartida)")
    boolean tieneDependenciasActivas(@Param("idPartida") Integer idPartida);
}
