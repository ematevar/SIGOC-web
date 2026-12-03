package com.sigoc.sigoc_web.modules.finanzas.infrastructure.adapters;

import com.sigoc.sigoc_web.modules.finanzas.domain.models.Ingreso;
import com.sigoc.sigoc_web.modules.finanzas.domain.ports.out.IngresoPort;
import com.sigoc.sigoc_web.modules.finanzas.infrastructure.entities.IngresoEntity;
import com.sigoc.sigoc_web.modules.finanzas.infrastructure.repositories.IngresoJpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Repository
public class IngresoJpaAdapter implements IngresoPort, com.sigoc.sigoc_web.modules.finanzas.api.ConsultaIngresoPorPago {

    private final IngresoJpaRepository repository;

    public IngresoJpaAdapter(IngresoJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional(readOnly = true)
    public java.util.Optional<Integer> buscarId(Integer idPago) {
        return idPago == null ? java.util.Optional.empty() : repository.findByIdPago(idPago).map(IngresoEntity::getIdIngreso);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Ingreso> findAllActivos() {
        return repository.findByActivoTrueOrderByFechaDescIdIngresoDesc().stream().map(this::toModel).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<Ingreso> findActivosByObra(Integer idObra) {
        return repository.findByIdObraAndActivoTrueOrderByFechaDescIdIngresoDesc(idObra)
                .stream().map(this::toModel).toList();
    }

    @Override
    @Transactional
    public Ingreso guardar(Ingreso ingreso) {
        IngresoEntity e = new IngresoEntity();
        e.setIdObra(ingreso.getIdObra());
        e.setIdPago(ingreso.getIdPago());
        e.setFecha(ingreso.getFecha());
        e.setConcepto(ingreso.getConcepto());
        e.setMonto(ingreso.getMonto());
        e.setActivo(true);
        return toModel(repository.saveAndFlush(e));
    }

    private Ingreso toModel(IngresoEntity e) {
        return new Ingreso(
                e.getIdIngreso(),
                e.getIdObra(),
                e.getIdPago(),
                e.getFecha(),
                e.getConcepto(),
                e.getMonto(),
                e.isActivo(),
                e.getFechaBorrado()
        );
    }
}
