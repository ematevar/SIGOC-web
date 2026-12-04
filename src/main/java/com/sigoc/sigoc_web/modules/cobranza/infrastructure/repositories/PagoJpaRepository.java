package com.sigoc.sigoc_web.modules.cobranza.infrastructure.repositories;

import com.sigoc.sigoc_web.modules.cobranza.infrastructure.entities.PagoEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface PagoJpaRepository extends JpaRepository<PagoEntity, Integer> {
    boolean existsByIdObraAndActivoTrue(Integer idObra);


    List<PagoEntity> findByActivoTrueOrderByIdPagoDesc();

    List<PagoEntity> findByIdObraAndActivoTrueOrderByIdPagoDesc(Integer idObra);

    Optional<PagoEntity> findByCodigoOperacion(String codigoOperacion);

    Optional<PagoEntity> findByIdCapturaExterna(String idCapturaExterna);

    List<PagoEntity> findByIdComprobanteAndEstadoAndActivoTrueAndFechaPagoGreaterThanEqualOrderByFechaPagoAsc(
            Integer idComprobante, String estado, LocalDateTime desde);

    List<PagoEntity> findByIdComprobanteAndClaveOrigenAndEstadoAndActivoTrueAndFechaPagoGreaterThanEqualOrderByFechaPagoAsc(
            Integer idComprobante, String claveOrigen, String estado, LocalDateTime desde);
}
