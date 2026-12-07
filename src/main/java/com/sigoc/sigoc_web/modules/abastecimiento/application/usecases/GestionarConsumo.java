package com.sigoc.sigoc_web.modules.abastecimiento.application.usecases;

import com.sigoc.sigoc_web.shared.kernel.exceptions.ReglaNegocioException;
import com.sigoc.sigoc_web.modules.abastecimiento.domain.models.ConsumoMaterial;
import com.sigoc.sigoc_web.modules.abastecimiento.domain.models.Material;
import com.sigoc.sigoc_web.modules.obras.api.ObraVista;
import com.sigoc.sigoc_web.modules.obras.api.PartidaVista;
import com.sigoc.sigoc_web.domain.models.UsuarioSesion;
import com.sigoc.sigoc_web.modules.abastecimiento.domain.ports.in.GestionarConsumoUseCase;
import com.sigoc.sigoc_web.modules.abastecimiento.domain.ports.out.ConsumoPort;
import com.sigoc.sigoc_web.modules.abastecimiento.domain.ports.out.StockMaterialPort;
import com.sigoc.sigoc_web.modules.obras.api.ConsultaObrasApi;
import com.sigoc.sigoc_web.modules.obras.api.ConsultaPartidasApi;
import com.sigoc.sigoc_web.support.autorizacion.api.PoliticaAcceso;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

/**
 * CU-08: Registro de consumos de materiales por partida y control de stock mínimo.
 */
public class GestionarConsumo implements GestionarConsumoUseCase {

    private final ConsumoPort consumoPort;
    private final StockMaterialPort materialPort;
    private final ConsultaPartidasApi partidaPort;
    private final ConsultaObrasApi obraPort;
    private final Clock clock;
    private final com.sigoc.sigoc_web.modules.abastecimiento.api.spi.ConsultaPresupuestoConsumo presupuesto;
    private final com.sigoc.sigoc_web.modules.abastecimiento.domain.ports.out.AutorizacionConsumoPort autorizaciones;
    private final com.sigoc.sigoc_web.support.auditoria.api.AuditoriaEventoPort auditoria;

    public GestionarConsumo(ConsumoPort consumoPort, StockMaterialPort materialPort,
                            ConsultaPartidasApi partidaPort, ConsultaObrasApi obraPort, Clock clock) {
        this(consumoPort,materialPort,partidaPort,obraPort,clock,null,null,null);
    }
    public GestionarConsumo(ConsumoPort consumoPort, StockMaterialPort materialPort,
            ConsultaPartidasApi partidaPort, ConsultaObrasApi obraPort, Clock clock,
            com.sigoc.sigoc_web.modules.abastecimiento.api.spi.ConsultaPresupuestoConsumo presupuesto,
            com.sigoc.sigoc_web.modules.abastecimiento.domain.ports.out.AutorizacionConsumoPort autorizaciones,
            com.sigoc.sigoc_web.support.auditoria.api.AuditoriaEventoPort auditoria) {
        this.consumoPort = consumoPort;
        this.materialPort = materialPort;
        this.partidaPort = partidaPort;
        this.obraPort = obraPort;
        this.clock = clock; this.presupuesto=presupuesto; this.autorizaciones=autorizaciones; this.auditoria=auditoria;
    }

    @Override
    public List<ConsumoMaterial> listar(UsuarioSesion actor, Integer idPartida) {
        PoliticaAcceso.verificar(actor, PoliticaAcceso.Permiso.VER_CONSUMOS);
        return idPartida != null ? consumoPort.findActivosByPartida(idPartida) : consumoPort.findAllActivos();
    }

    @Override
    public ResultadoConsumo registrar(UsuarioSesion actor, Integer idMaterial, Integer idPartida,
                                      LocalDate fechaConsumo, BigDecimal cantidad) {
        PoliticaAcceso.verificar(actor, PoliticaAcceso.Permiso.REGISTRAR_CONSUMOS);
        if (idMaterial == null || idMaterial <= 0 || idPartida == null || idPartida <= 0) {
            throw new ReglaNegocioException("Selecciona material y partida.");
        }
        if (fechaConsumo == null || fechaConsumo.isAfter(LocalDate.now(clock))) {
            throw new ReglaNegocioException("La fecha de consumo no es válida ni puede ser futura.");
        }
        BigDecimal cantBd = cantidad == null ? null : cantidad.setScale(2, RoundingMode.HALF_UP);
        if (cantBd == null || cantBd.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ReglaNegocioException("La cantidad debe ser mayor que cero.");
        }

        PartidaVista partida = partidaPort.findPartida(idPartida).filter(PartidaVista::isActivo).orElse(null);
        if (partida == null) {
            throw new ReglaNegocioException("La partida seleccionada no existe o está inactiva.");
        }
        ObraVista obra = obraPort.findById(partida.getIdObra()).orElse(null);
        if (obra == null || !obra.isOperable()) {
            throw new ReglaNegocioException("Solo se puede registrar consumo de materiales en partidas de una obra activa (RF-08).");
        }
        Material material = materialPort.findByIdParaActualizar(idMaterial).filter(Material::isActivo).orElse(null);
        if (material == null) {
            throw new ReglaNegocioException("El material seleccionado no existe o está inactivo.");
        }

        BigDecimal stockDisponible = material.getStockActual();
        if (stockDisponible.compareTo(cantBd) < 0) {
            throw new ReglaNegocioException("Stock insuficiente. Disponible: " + stockDisponible);
        }

        BigDecimal desvio = null;
        if (presupuesto != null) {
            var referencia = presupuesto.consultar(idPartida,idMaterial);
            if (referencia.cantidad() == null || referencia.cantidad().signum() <= 0)
                throw new ReglaNegocioException("Presupuesta este material en la partida antes de registrar salidas.");
            BigDecimal total = consumoPort.sumaCantidadPorPartidaYMaterial(idPartida,idMaterial).add(cantBd);
            BigDecimal limite = referencia.cantidad().max(autorizaciones.limite(idPartida,idMaterial,LocalDate.now(clock)));
            if (total.compareTo(limite)>0) throw new ReglaNegocioException("La salida excede el presupuesto. Solicita autorización al Gerente.");
            desvio = total.multiply(new BigDecimal("100")).divide(referencia.cantidad(),2,RoundingMode.HALF_UP).subtract(referencia.avance());
            if (desvio.signum()>0) auditoria.registrar(com.sigoc.sigoc_web.support.auditoria.api.AuditoriaEvento.crear(clock,actor,
                    "ALERTA_DESVIO_CONSUMO","partida",String.valueOf(idPartida),"ALERTA","Material "+idMaterial+": desvío "+desvio+" puntos porcentuales"));
        }
        ConsumoMaterial consumo = new ConsumoMaterial(
                null, idPartida, idMaterial, fechaConsumo, cantBd, actor.idUsuario(), true, null);
        ConsumoMaterial guardado = consumoPort.guardar(consumo);

        BigDecimal nuevoStock = stockDisponible.subtract(cantBd).setScale(2, RoundingMode.HALF_UP);
        materialPort.actualizarStock(idMaterial, nuevoStock, null);

        boolean alerta = material.getStockMinimo() != null
                && nuevoStock.compareTo(material.getStockMinimo()) <= 0;
        return new ResultadoConsumo(guardado, nuevoStock, alerta, desvio, desvio != null && desvio.signum()>0);
    }

    @Override
    public BigDecimal obtenerAcumulado(UsuarioSesion actor, Integer idPartida, Integer idMaterial) {
        PoliticaAcceso.verificar(actor, PoliticaAcceso.Permiso.VER_CONSUMOS);
        return consumoPort.sumaCantidadPorPartidaYMaterial(idPartida, idMaterial);
    }
    @Override
    public long autorizar(UsuarioSesion actor,Integer idPartida,Integer idMaterial,BigDecimal limite,LocalDate validoHasta,String motivo) {
        PoliticaAcceso.verificar(actor,PoliticaAcceso.Permiso.AUTORIZAR_SOBRECONSUMO);
        if(limite!=null) limite=limite.setScale(2,RoundingMode.HALF_UP);
        if(limite==null || limite.signum()<=0 || validoHasta==null || validoHasta.isBefore(LocalDate.now(clock)) || motivo==null || motivo.isBlank() || motivo.length()>300)
            throw new ReglaNegocioException("Indica un límite acumulado, vigencia y motivo (máximo 300 caracteres).");
        var partida=partidaPort.findPartida(idPartida).filter(PartidaVista::isActivo).orElseThrow(()->new ReglaNegocioException("Partida inválida."));
        var obra=obraPort.findById(partida.getIdObra()).orElseThrow(()->new ReglaNegocioException("Obra inválida."));
        if(!obra.isOperable()) throw new ReglaNegocioException("La obra está cerrada.");
        materialPort.findByIdParaActualizar(idMaterial).filter(Material::isActivo).orElseThrow(()->new ReglaNegocioException("Material inválido."));
        var referencia=presupuesto.consultar(idPartida,idMaterial);
        if(referencia.cantidad()==null || limite.compareTo(referencia.cantidad())<=0) throw new ReglaNegocioException("El límite debe superar un presupuesto existente.");
        long id=autorizaciones.autorizar(idPartida,idMaterial,limite.setScale(2,RoundingMode.HALF_UP),validoHasta,motivo.trim(),actor.idUsuario());
        auditoria.registrar(com.sigoc.sigoc_web.support.auditoria.api.AuditoriaEvento.crear(clock,actor,"AUTORIZAR_SOBRECONSUMO","autorizacion_consumo",String.valueOf(id),"EXITO",
                "Partida "+idPartida+", material "+idMaterial+", límite "+limite+", vence "+validoHasta+": "+motivo.trim()));
        return id;
    }

    @Override
    public EvaluacionConsumo evaluar(UsuarioSesion actor,Integer idPartida,Integer idMaterial,BigDecimal cantidad) {
        PoliticaAcceso.verificar(actor,PoliticaAcceso.Permiso.VER_CONSUMOS);
        if(cantidad==null || cantidad.signum()<0) throw new ReglaNegocioException("Indica una cantidad no negativa.");
        var referencia=presupuesto.consultar(idPartida,idMaterial);
        BigDecimal acumulado=consumoPort.sumaCantidadPorPartidaYMaterial(idPartida,idMaterial).add(cantidad);
        if(referencia.cantidad()==null || referencia.cantidad().signum()<=0)
            return new EvaluacionConsumo(null,acumulado,null,referencia.avance(),null,BigDecimal.ZERO,true);
        BigDecimal pct=acumulado.multiply(new BigDecimal("100")).divide(referencia.cantidad(),2,RoundingMode.HALF_UP);
        BigDecimal limite=referencia.cantidad().max(autorizaciones.limite(idPartida,idMaterial,LocalDate.now(clock)));
        return new EvaluacionConsumo(referencia.cantidad(),acumulado,pct,referencia.avance(),pct.subtract(referencia.avance()),limite,acumulado.compareTo(limite)>0);
    }

}
