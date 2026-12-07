package com.sigoc.sigoc_web.modules.finanzas.application.usecases;

import com.sigoc.sigoc_web.shared.kernel.exceptions.ReglaNegocioException;
import com.sigoc.sigoc_web.modules.finanzas.domain.models.Egreso;
import com.sigoc.sigoc_web.modules.obras.api.ObraVista;
import com.sigoc.sigoc_web.domain.models.UsuarioSesion;
import com.sigoc.sigoc_web.modules.finanzas.domain.ports.in.GestionarEgresoUseCase;
import com.sigoc.sigoc_web.modules.finanzas.domain.ports.out.EgresoPort;
import com.sigoc.sigoc_web.modules.obras.api.BloqueoObrasApi;
import com.sigoc.sigoc_web.support.autorizacion.api.PoliticaAcceso;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

/**
 * CU-15: Registro y consulta de egresos directos de tipo 'Otro' asociados a una obra activa.
 */
public class GestionarEgreso implements GestionarEgresoUseCase {

    private final EgresoPort egresoPort;
    private final BloqueoObrasApi obraPort;
    private final Clock clock;
    private final com.sigoc.sigoc_web.modules.finanzas.domain.ports.out.ImputacionEgresoPort imputaciones;
    private final com.sigoc.sigoc_web.modules.obras.api.ConsultaPartidasApi partidas;
    private final com.sigoc.sigoc_web.support.auditoria.api.AuditoriaEventoPort auditoria;

    public GestionarEgreso(EgresoPort egresoPort, BloqueoObrasApi obraPort, Clock clock) {
        this(egresoPort,obraPort,clock,null,null,null);
    }
    public GestionarEgreso(EgresoPort egresoPort, BloqueoObrasApi obraPort, Clock clock,
            com.sigoc.sigoc_web.modules.finanzas.domain.ports.out.ImputacionEgresoPort imputaciones,
            com.sigoc.sigoc_web.modules.obras.api.ConsultaPartidasApi partidas,
            com.sigoc.sigoc_web.support.auditoria.api.AuditoriaEventoPort auditoria) {
        this.egresoPort = egresoPort;
        this.obraPort = obraPort;
        this.clock = clock;
        this.imputaciones = imputaciones; this.partidas = partidas; this.auditoria = auditoria;
    }

    @Override
    public Egreso imputar(UsuarioSesion actor, Integer idEgreso, Integer idPartida) {
        PoliticaAcceso.verificar(actor, PoliticaAcceso.Permiso.GESTIONAR_EGRESOS);
        Egreso egreso = imputaciones.bloquear(idEgreso).filter(Egreso::isActivo)
                .orElseThrow(() -> new ReglaNegocioException("El egreso no existe o está inactivo."));
        if (idPartida != null) {
            var partida = partidas.findPartida(idPartida).filter(com.sigoc.sigoc_web.modules.obras.api.PartidaVista::isActivo)
                    .orElseThrow(() -> new ReglaNegocioException("La partida no existe o está inactiva."));
            if (!egreso.getIdObra().equals(partida.getIdObra())) throw new ReglaNegocioException("La partida pertenece a otra obra.");
        }
        Integer anterior = egreso.getIdPartida();
        Egreso resultado = imputaciones.imputar(idEgreso,idPartida);
        auditoria.registrar(com.sigoc.sigoc_web.support.auditoria.api.AuditoriaEvento.crear(clock, actor,
                "IMPUTAR_EGRESO", "egreso", String.valueOf(idEgreso), "EXITO", "Partida " + anterior + " -> " + idPartida));
        return resultado;
    }

    @Override
    public List<Egreso> listar(UsuarioSesion actor, Integer idObra) {
        PoliticaAcceso.verificar(actor, PoliticaAcceso.Permiso.VER_EGRESOS);
        return idObra != null ? egresoPort.findActivosByObra(idObra) : egresoPort.findAllActivos();
    }

    @Override
    public Egreso registrar(UsuarioSesion actor, Integer idObra, LocalDate fecha,
                            String concepto, BigDecimal monto) {
        PoliticaAcceso.verificar(actor, PoliticaAcceso.Permiso.GESTIONAR_EGRESOS);
        BigDecimal montoBd = monto == null ? null : monto.setScale(2, RoundingMode.HALF_UP);
        if (idObra == null || idObra <= 0 || fecha == null || fecha.isAfter(LocalDate.now(clock))
                || concepto == null || concepto.isBlank()
                || montoBd == null || montoBd.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ReglaNegocioException("Verifica obra, fecha, concepto y monto válido.");
        }

        ObraVista obra = obraPort.findByIdParaActualizar(idObra).orElse(null);
        if (obra == null || !obra.isOperable()) {
            throw new ReglaNegocioException("La obra no existe o está cerrada (RF-15).");
        }

        String conceptoLimpio = concepto.trim();
        if (conceptoLimpio.length() > 150) {
            conceptoLimpio = conceptoLimpio.substring(0, 150);
        }

        Egreso egreso = new Egreso();
        egreso.setIdObra(idObra);
        egreso.setFecha(fecha);
        egreso.setTipoEgreso("Otro");
        egreso.setConcepto(conceptoLimpio);
        egreso.setMonto(montoBd);
        egreso.setActivo(true);
        return egresoPort.guardar(egreso);
    }
}
