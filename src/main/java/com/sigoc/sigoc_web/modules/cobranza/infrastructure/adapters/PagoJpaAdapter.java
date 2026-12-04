package com.sigoc.sigoc_web.modules.cobranza.infrastructure.adapters;

import com.sigoc.sigoc_web.modules.cobranza.domain.models.Pago;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.PagoPort;
import com.sigoc.sigoc_web.modules.cobranza.infrastructure.entities.PagoEntity;
import com.sigoc.sigoc_web.modules.cobranza.infrastructure.repositories.PagoJpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public class PagoJpaAdapter implements PagoPort {

    private final PagoJpaRepository repository;

    private final com.sigoc.sigoc_web.modules.finanzas.api.ConsultaIngresoPorPago ingresos;

    public PagoJpaAdapter(PagoJpaRepository repository, com.sigoc.sigoc_web.modules.finanzas.api.ConsultaIngresoPorPago ingresos) {
        this.ingresos = ingresos;
        this.repository = repository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Pago> findAllActivos() {
        return toModels(repository.findByActivoTrueOrderByIdPagoDesc());
    }

    @Override
    @Transactional(readOnly = true)
    public List<Pago> findActivosByObra(Integer idObra) {
        return toModels(repository.findByIdObraAndActivoTrueOrderByIdPagoDesc(idObra));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Pago> findById(Integer idPago) {
        return repository.findById(idPago).map(this::toModel);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Pago> findByCodigoOperacion(String codigoOperacion) {
        return repository.findByCodigoOperacion(codigoOperacion).map(this::toModel);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Pago> findByIdCapturaExterna(String idCapturaExterna) {
        return repository.findByIdCapturaExterna(idCapturaExterna).map(this::toModel);
    }

    @Override
    @Transactional(readOnly = true)
    public List<LocalDateTime> findFechasRechazosDesde(Integer idComprobante, LocalDateTime desde) {
        if (idComprobante == null) {
            return List.of();
        }
        return repository
                .findByIdComprobanteAndEstadoAndActivoTrueAndFechaPagoGreaterThanEqualOrderByFechaPagoAsc(
                        idComprobante, "RECHAZADO", desde != null ? desde : LocalDateTime.of(2000, 1, 1, 0, 0))
                .stream().map(PagoEntity::getFechaPago).toList();
    }

    @Override
    @Transactional(readOnly=true)
    public List<LocalDateTime> findFechasRechazosPorOrigen(Integer comprobante,LocalDateTime desde,String origen) {
        if(comprobante==null)return List.of();
        return repository.findByIdComprobanteAndClaveOrigenAndEstadoAndActivoTrueAndFechaPagoGreaterThanEqualOrderByFechaPagoAsc(
                comprobante,origen,"RECHAZADO",desde!=null?desde:LocalDateTime.of(2000,1,1,0,0))
                .stream().map(PagoEntity::getFechaPago).toList();
    }

    @Override
    @Transactional
    public Pago guardar(Pago pago) {
        PagoEntity entity = pago.getIdPago() != null
                ? repository.findById(pago.getIdPago()).orElseGet(PagoEntity::new)
                : new PagoEntity();
        entity.setClaveOrigen(pago.getClaveOrigen());
        entity.setIdObra(pago.getIdObra());
        entity.setIdValorizacion(pago.getIdValorizacion());
        entity.setIdComprobante(pago.getIdComprobante());
        entity.setMonto(pago.getMonto());
        entity.setMetodoPago(pago.getMetodoPago());
        entity.setCodigoOperacion(pago.getCodigoOperacion());
        entity.setPasarela(pago.getPasarela() != null ? pago.getPasarela() : "PASARELA_SIMULADA");
        entity.setIdOrdenExterna(pago.getIdOrdenExterna());
        entity.setIdCapturaExterna(pago.getIdCapturaExterna());
        entity.setMontoCobro(pago.getMontoCobro());
        entity.setMonedaCobro(pago.getMonedaCobro() != null ? pago.getMonedaCobro() : "PEN");
        entity.setTipoCambio(pago.getTipoCambio());
        entity.setMarcaTarjeta(pago.getMarcaTarjeta());
        entity.setUltimos4(pago.getUltimos4());
        entity.setMotivo(pago.getMotivo());
        entity.setFechaPago(pago.getFechaPago());
        entity.setEstado(pago.getEstado());
        entity.setActivo(pago.isActivo());
        entity.setFechaBorrado(pago.getFechaBorrado());
        return toModel(repository.saveAndFlush(entity));
    }

    private List<Pago> toModels(List<PagoEntity> filas) {
        var referencias=ingresos.buscarIds(filas.stream().map(PagoEntity::getIdPago).toList());
        return filas.stream().map(e->toModel(e,referencias.get(e.getIdPago()))).toList();
    }
    private Pago toModel(PagoEntity e) { return toModel(e,ingresos.buscarId(e.getIdPago()).orElse(null)); }
    private Pago toModel(PagoEntity e,Integer ingreso) {
        Pago modelo = new Pago(
                e.getIdPago(),
                e.getIdObra(),
                e.getIdValorizacion(),
                e.getIdComprobante(),
                ingreso,
                e.getMonto(),
                e.getMetodoPago(),
                e.getCodigoOperacion(),
                e.getPasarela(),
                e.getIdOrdenExterna(),
                e.getIdCapturaExterna(),
                e.getMontoCobro(),
                e.getMonedaCobro(),
                e.getTipoCambio(),
                e.getMarcaTarjeta(),
                e.getUltimos4(),
                e.getMotivo(),
                e.getFechaPago(),
                e.getEstado(),
                e.isActivo(),
                e.getFechaBorrado()
        );
        modelo.setClaveOrigen(e.getClaveOrigen());
        return modelo;
    }
}
