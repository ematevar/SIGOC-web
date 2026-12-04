package com.sigoc.sigoc_web.modules.cobranza.domain.ports.out;

import com.sigoc.sigoc_web.modules.cobranza.domain.models.Pago;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface PagoPort {
    List<Pago> findAllActivos();

    List<Pago> findActivosByObra(Integer idObra);

    Optional<Pago> findById(Integer idPago);

    Optional<Pago> findByCodigoOperacion(String codigoOperacion);

    Optional<Pago> findByIdCapturaExterna(String idCapturaExterna);

    /**
     * Fechas de los intentos RECHAZADOS de un comprobante desde una fecha dada, en orden ascendente.
     */
    List<LocalDateTime> findFechasRechazosDesde(Integer idComprobante, LocalDateTime desde);

    List<LocalDateTime> findFechasRechazosPorOrigen(Integer idComprobante, LocalDateTime desde, String origen);

    Pago guardar(Pago pago);
}
