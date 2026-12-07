package com.sigoc.sigoc_web.modules.obras.infrastructure.adapters;

import com.sigoc.sigoc_web.modules.obras.domain.models.AvancePartida;
import com.sigoc.sigoc_web.modules.obras.domain.ports.out.AvancePartidaPort;
import com.sigoc.sigoc_web.modules.obras.infrastructure.entities.AvancePartidaEntity;
import com.sigoc.sigoc_web.modules.obras.infrastructure.repositories.AvancePartidaJpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Repository
public class AvancePartidaJpaAdapter implements AvancePartidaPort {

    private final AvancePartidaJpaRepository repository;

    public AvancePartidaJpaAdapter(AvancePartidaJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<AvancePartida> findActivosByPartida(Integer idPartida) {
        return repository.findByIdPartidaAndActivoTrueOrderByFechaReporteDescIdAvanceDesc(idPartida)
                .stream().map(this::toModel).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<AvancePartida> findActivosByObra(Integer idObra) {
        return repository.findActivosByObra(idObra).stream().map(this::toModel).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<AvancePartida> findAllActivos() {
        return repository.findByActivoTrueOrderByFechaReporteDescIdAvanceDesc()
                .stream().map(this::toModel).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<AvancePartida> findUltimoActivoByPartida(Integer idPartida) {
        // En escritura, lectura actual de InnoDB tras serializar por obra; no usa un snapshot previo.
        if (!org.springframework.transaction.support.TransactionSynchronizationManager.isCurrentTransactionReadOnly()) {
            return repository.findUltimosParaActualizar(idPartida, org.springframework.data.domain.PageRequest.of(0,1))
                    .stream().findFirst().map(this::toModel);
        }
        return repository.findTopByIdPartidaAndActivoTrueOrderByFechaReporteDescIdAvanceDesc(idPartida)
                .map(this::toModel);
    }

    @Override
    @Transactional
    public AvancePartida guardar(AvancePartida avance) {
        AvancePartidaEntity e = new AvancePartidaEntity();
        e.setIdPartida(avance.getIdPartida());
        e.setFechaReporte(avance.getFechaReporte());
        e.setPorcentajeAvance(avance.getPorcentajeAvance());
        e.setObservaciones(avance.getObservaciones());
        e.setIdUsuario(avance.getIdUsuario());
        e.setMetradoEjecutado(avance.getMetradoEjecutado());
        e.setActivo(avance.isActivo());
        return toModel(repository.saveAndFlush(e));
    }

    private AvancePartida toModel(AvancePartidaEntity e) {
        AvancePartida avance = new AvancePartida(
                e.getIdAvance(),
                e.getIdPartida(),
                e.getFechaReporte(),
                e.getPorcentajeAvance(),
                e.getObservaciones(),
                e.getIdUsuario(),
                e.isActivo(),
                e.getFechaBorrado()
        );
        avance.setMetradoEjecutado(e.getMetradoEjecutado());
        return avance;
    }
}
