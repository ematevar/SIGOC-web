package com.sigoc.sigoc_web.modules.identidad.infrastructure.adapters;

import com.sigoc.sigoc_web.modules.identidad.domain.models.Rol;
import com.sigoc.sigoc_web.modules.identidad.domain.ports.out.RolPort;
import com.sigoc.sigoc_web.modules.identidad.infrastructure.entities.RolEntity;
import com.sigoc.sigoc_web.modules.identidad.infrastructure.repositories.RolJpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class RolJpaAdapter implements RolPort {
    private final RolJpaRepository repository;
    public RolJpaAdapter(RolJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public List<Rol> findAll() {
        return repository.findAll().stream()
                .map(this::toModel)
                .toList();
    }

    @Override
    public Optional<Rol> findById(Integer idRol) {
        return repository.findById(idRol)
                .map(this::toModel);
    }

    @Override
    public List<Rol> findAllActivos() {
        return repository.findByActivoTrueOrderByIdRol().stream()
                .map(this::toModel)
                .toList();
    }

    @Override
    public Optional<Rol> findActivoById(Integer idRol) {
        return repository.findByIdRolAndActivoTrue(idRol)
                .map(this::toModel);
    }

    private  Rol toModel(RolEntity entity) {
        return new Rol(entity.getIdRol(), entity.getNombreRol());
    }
}
