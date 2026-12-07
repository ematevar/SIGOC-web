package com.sigoc.sigoc_web.modules.obras.infrastructure.adapters;

import com.sigoc.sigoc_web.modules.obras.domain.models.PartidaDependencia;
import com.sigoc.sigoc_web.modules.obras.domain.models.TipoDependencia;
import com.sigoc.sigoc_web.modules.obras.domain.ports.out.DependenciaPartidaPort;
import com.sigoc.sigoc_web.modules.obras.infrastructure.entities.PartidaDependenciaEntity;
import com.sigoc.sigoc_web.modules.obras.infrastructure.repositories.PartidaDependenciaJpaRepository;
import com.sigoc.sigoc_web.shared.kernel.exceptions.RecursoNoEncontradoException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public class PartidaDependenciaJpaAdapter implements DependenciaPartidaPort {

    private final PartidaDependenciaJpaRepository repository;

    public PartidaDependenciaJpaAdapter(PartidaDependenciaJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<PartidaDependencia> findActivasByObra(Integer idObra) {
        return repository.findByIdObraAndActivoTrueOrderByIdDependenciaAsc(idObra)
                .stream().map(this::toModel).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<PartidaDependencia> findActivasByPartida(Integer idPartida) {
        return repository.findActivasByPartida(idPartida)
                .stream().map(this::toModel).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<PartidaDependencia> findById(Integer idDependencia) {
        return repository.findById(idDependencia).map(this::toModel);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean existeActiva(Integer idPartidaOrigen, Integer idPartidaDestino) {
        return repository.existsByIdPartidaOrigenAndIdPartidaDestinoAndActivoTrue(idPartidaOrigen, idPartidaDestino);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean tieneDependenciasActivas(Integer idPartida) {
        return repository.tieneDependenciasActivas(idPartida);
    }

    @Override
    @Transactional
    public PartidaDependencia guardar(PartidaDependencia d) {
        PartidaDependenciaEntity e = d.getIdDependencia() == null
                ? new PartidaDependenciaEntity()
                : repository.findById(d.getIdDependencia())
                        .orElseThrow(() -> new RecursoNoEncontradoException("No se encontró la dependencia."));
        e.setIdObra(d.getIdObra());
        e.setIdPartidaOrigen(d.getIdPartidaOrigen());
        e.setIdPartidaDestino(d.getIdPartidaDestino());
        e.setTipo(d.getTipo().name());
        e.setDesfaseDias(d.getDesfaseDias());
        e.setActivo(d.isActivo());
        e.setFechaBorrado(d.getFechaBorrado());
        return toModel(repository.saveAndFlush(e));
    }

    @Override
    @Transactional
    public void desactivar(Integer idDependencia) {
        PartidaDependenciaEntity e = repository.findById(idDependencia)
                .orElseThrow(() -> new RecursoNoEncontradoException("No se encontró la dependencia."));
        e.setActivo(false);
        e.setFechaBorrado(LocalDateTime.now());
        repository.saveAndFlush(e);
    }

    private PartidaDependencia toModel(PartidaDependenciaEntity e) {
        return new PartidaDependencia(
                e.getIdDependencia(),
                e.getIdObra(),
                e.getIdPartidaOrigen(),
                e.getIdPartidaDestino(),
                TipoDependencia.valueOf(e.getTipo()),
                e.getDesfaseDias(),
                e.isActivo(),
                e.getFechaBorrado()
        );
    }
}
