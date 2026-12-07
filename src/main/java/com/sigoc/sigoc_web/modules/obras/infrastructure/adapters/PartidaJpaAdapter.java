package com.sigoc.sigoc_web.modules.obras.infrastructure.adapters;

import com.sigoc.sigoc_web.shared.kernel.exceptions.RecursoNoEncontradoException;
import com.sigoc.sigoc_web.modules.obras.domain.models.Partida;
import com.sigoc.sigoc_web.modules.obras.domain.ports.out.PartidaPort;
import com.sigoc.sigoc_web.modules.obras.infrastructure.entities.PartidaEntity;
import com.sigoc.sigoc_web.modules.obras.infrastructure.repositories.PartidaJpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public class PartidaJpaAdapter implements PartidaPort {

    private final PartidaJpaRepository repository;
    @jakarta.persistence.PersistenceContext
    private jakarta.persistence.EntityManager entityManager;

    public PartidaJpaAdapter(PartidaJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Partida> findAllActivas() {
        return repository.findByActivoTrueOrderByIdPartidaDesc().stream().map(this::toModel).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<Partida> findActivasByObra(Integer idObra) {
        return repository.findByIdObraAndActivoTrueOrderByIdPartidaDesc(idObra).stream().map(this::toModel).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Partida> findById(Integer idPartida) {
        return repository.findById(idPartida).map(this::toModel);
    }

    @Override
    @Transactional
    public Optional<Partida> findByIdParaActualizar(Integer idPartida) {
        return repository.findById(idPartida).map(entidad -> {
            // El primer acceso puede estar en el contexto JPA anterior al bloqueo de obra.
            entityManager.refresh(entidad,jakarta.persistence.LockModeType.PESSIMISTIC_WRITE);
            return toModel(entidad);
        });
    }

    @Override
    @Transactional
    public BigDecimal sumaPesosActivos(Integer idObra, Integer idPartidaExcluir) {
        return repository.findActivasParaActualizar(idObra).stream()
                .filter(p -> !java.util.Objects.equals(p.getIdPartida(), idPartidaExcluir))
                .map(PartidaEntity::getPesoPresupuestal).reduce(BigDecimal.ZERO, BigDecimal::add);
    }


    @Override
    @Transactional
    public Partida guardar(Partida partida) {
        PartidaEntity e = partida.getIdPartida() == null
                ? new PartidaEntity()
                : repository.findById(partida.getIdPartida())
                        .orElseThrow(() -> new RecursoNoEncontradoException("No se encontró la partida."));
        e.setIdObra(partida.getIdObra());
        e.setNombre(partida.getNombre());
        e.setUnidadMedida(partida.getUnidadMedida());
        e.setMetradoPlanificado(partida.getMetradoPlanificado());
        e.setPesoPresupuestal(partida.getPesoPresupuestal());
        e.setFechaInicioPlan(partida.getFechaInicioPlan());
        e.setFechaFinPlan(partida.getFechaFinPlan());
        e.setCritica(partida.isCritica());
        e.setActivo(partida.isActivo());
        return toModel(repository.saveAndFlush(e));
    }

    @Override
    @Transactional
    public void desactivar(Integer idPartida) {
        PartidaEntity e = repository.findById(idPartida)
                .orElseThrow(() -> new RecursoNoEncontradoException("No se encontró la partida."));
        e.setActivo(false);
        e.setFechaBorrado(LocalDateTime.now());
    }

    private Partida toModel(PartidaEntity e) {
        Partida partida = new Partida(
                e.getIdPartida(),
                e.getIdObra(),
                e.getNombre(),
                e.getUnidadMedida(),
                e.getMetradoPlanificado(),
                e.getPesoPresupuestal(),
                e.isActivo(),
                e.getFechaBorrado()
        );
        partida.setFechaInicioPlan(e.getFechaInicioPlan());
        partida.setFechaFinPlan(e.getFechaFinPlan());
        partida.setCritica(e.isCritica());
        return partida;
    }
}
