package com.sigoc.sigoc_web.modules.personal.infrastructure.adapters;

import com.sigoc.sigoc_web.modules.personal.domain.models.EmbeddingFacial;
import com.sigoc.sigoc_web.modules.personal.domain.models.PlantillaFacial;
import com.sigoc.sigoc_web.modules.personal.domain.ports.out.CifradorBiometricoPort;
import com.sigoc.sigoc_web.modules.personal.domain.ports.out.PlantillaFacialPort;
import com.sigoc.sigoc_web.modules.personal.infrastructure.entities.PlantillaFacialEntity;
import com.sigoc.sigoc_web.modules.personal.infrastructure.repositories.PlantillaFacialJpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public class PlantillaFacialJpaAdapter implements PlantillaFacialPort {

    private final PlantillaFacialJpaRepository repository;
    private final CifradorBiometricoPort cifrador;

    public PlantillaFacialJpaAdapter(PlantillaFacialJpaRepository repository, CifradorBiometricoPort cifrador) {
        this.repository = repository;
        this.cifrador = cifrador;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<PlantillaFacial> findActivaByEmpleado(Integer idEmpleado) {
        return repository.findByIdEmpleadoAndActivoTrue(idEmpleado).stream()
                .filter(e -> e.getEmbeddingCifrado() != null)
                .findFirst()
                .map(this::toModel);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PlantillaFacial> findAllActivas() {
        return repository.findByActivoTrueOrderByIdEmpleado().stream()
                .filter(e -> e.getEmbeddingCifrado() != null)
                .map(this::toModel)
                .toList();
    }

    @Override
    @Transactional
    public PlantillaFacial guardar(PlantillaFacial plantilla) {
        PlantillaFacialEntity e = new PlantillaFacialEntity();
        e.setIdEmpleado(plantilla.idEmpleado());
        e.setEmbeddingCifrado(cifrador.cifrar(plantilla.embedding().valores()));
        e.setModelo(plantilla.modelo());
        e.setCalidad(BigDecimal.valueOf(plantilla.calidad()).setScale(4, RoundingMode.HALF_UP));
        e.setFechaConsentimiento(plantilla.fechaConsentimiento());
        e.setActivo(plantilla.activo());
        return toModel(repository.saveAndFlush(e));
    }

    @Override
    @Transactional
    public void desactivarPorEmpleado(Integer idEmpleado, LocalDateTime fechaBorrado) {
        List<PlantillaFacialEntity> activas = repository.findByIdEmpleadoAndActivoTrue(idEmpleado);
        for (PlantillaFacialEntity e : activas) {
            e.setActivo(false);
            e.setFechaBorrado(fechaBorrado);
            e.setEmbeddingCifrado(null);
        }
        repository.saveAllAndFlush(activas);
    }

    private PlantillaFacial toModel(PlantillaFacialEntity e) {
        return new PlantillaFacial(e.getIdPlantilla(), e.getIdEmpleado(),
                new EmbeddingFacial(cifrador.descifrar(e.getEmbeddingCifrado())), e.getModelo(),
                e.getCalidad().doubleValue(), e.getFechaConsentimiento(), e.isActivo());
    }
}
