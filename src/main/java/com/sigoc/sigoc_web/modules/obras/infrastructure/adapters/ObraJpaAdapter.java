package com.sigoc.sigoc_web.modules.obras.infrastructure.adapters;

import com.sigoc.sigoc_web.shared.kernel.exceptions.RecursoNoEncontradoException;
import com.sigoc.sigoc_web.modules.obras.domain.models.Obra;
import com.sigoc.sigoc_web.modules.obras.domain.ports.out.AdministracionObraPort;
import com.sigoc.sigoc_web.modules.obras.infrastructure.entities.ObraEntity;
import com.sigoc.sigoc_web.modules.obras.infrastructure.repositories.ObraJpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public class ObraJpaAdapter implements AdministracionObraPort {

    private final ObraJpaRepository repository;

    public ObraJpaAdapter(ObraJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Obra> findAllActivas() {
        return repository.findByActivoTrueOrderByIdObraDesc().stream().map(this::toModel).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Obra> findById(Integer idObra) {
        return repository.findById(idObra).map(this::toModel);
    }

    @Override
    @Transactional
    public Optional<Obra> findByIdParaActualizar(Integer idObra) {
        return repository.findByIdParaActualizar(idObra).map(this::toModel);
    }

    @Override
    @Transactional
    public Obra guardar(Obra obra) {
        ObraEntity e = obra.getIdObra() == null
                ? new ObraEntity()
                : repository.findById(obra.getIdObra())
                        .orElseThrow(() -> new RecursoNoEncontradoException("No se encontró la obra."));
        e.setIdCliente(obra.getIdCliente());
        e.setNombre(obra.getNombre());
        e.setCliente(obra.getCliente());
        e.setUbicacion(obra.getUbicacion());
        e.setPresupuestoTotal(obra.getPresupuestoTotal());
        e.setFechaInicioPlan(obra.getFechaInicioPlan());
        e.setFechaFinPlan(obra.getFechaFinPlan());
        e.setEstado(obra.getEstado());
        e.setActivo(obra.isActivo());
        return toModel(repository.saveAndFlush(e));
    }


    @Override
    @Transactional
    public void desactivar(Integer idObra) {
        ObraEntity e = repository.findById(idObra)
                .orElseThrow(() -> new RecursoNoEncontradoException("No se encontró la obra."));
        e.setActivo(false);
        e.setFechaBorrado(LocalDateTime.now());
    }

    @Override
    @Transactional
    public void cerrar(Integer idObra) {
        ObraEntity e = repository.findById(idObra)
                .filter(ObraEntity::isActivo)
                .orElseThrow(() -> new RecursoNoEncontradoException("No se encontró la obra."));
        e.setEstado("Finalizada");
    }

    private Obra toModel(ObraEntity e) {
        return new Obra(
                e.getIdObra(),
                e.getIdCliente(),
                e.getNombre(),
                e.getCliente(),
                e.getUbicacion(),
                e.getPresupuestoTotal(),
                e.getFechaInicioPlan(),
                e.getFechaFinPlan(),
                e.getEstado(),
                e.isActivo(),
                e.getFechaBorrado()
        );
    }
}
