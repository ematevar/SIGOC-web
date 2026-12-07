package com.sigoc.sigoc_web.modules.obras.application.usecases;

import com.sigoc.sigoc_web.domain.models.UsuarioSesion;
import com.sigoc.sigoc_web.modules.obras.domain.models.Obra;
import com.sigoc.sigoc_web.modules.obras.domain.models.Partida;
import com.sigoc.sigoc_web.modules.obras.domain.models.PartidaDependencia;
import com.sigoc.sigoc_web.modules.obras.domain.models.TipoDependencia;
import com.sigoc.sigoc_web.modules.obras.domain.ports.in.GestionarDependenciaUseCase;
import com.sigoc.sigoc_web.modules.obras.domain.ports.out.BloqueoObraPort;
import com.sigoc.sigoc_web.modules.obras.domain.ports.out.DependenciaPartidaPort;
import com.sigoc.sigoc_web.modules.obras.domain.ports.out.PartidaPort;
import com.sigoc.sigoc_web.modules.obras.domain.services.CalculoRutaCritica;
import com.sigoc.sigoc_web.shared.kernel.exceptions.RecursoNoEncontradoException;
import com.sigoc.sigoc_web.shared.kernel.exceptions.ReglaNegocioException;
import com.sigoc.sigoc_web.support.auditoria.api.AuditoriaEvento;
import com.sigoc.sigoc_web.support.auditoria.api.AuditoriaEventoPort;
import com.sigoc.sigoc_web.support.autorizacion.api.PoliticaAcceso;

import java.time.Clock;
import java.util.List;
import java.util.Map;

public class GestionarDependencia implements GestionarDependenciaUseCase {

    private final DependenciaPartidaPort dependenciaPort;
    private final PartidaPort partidaPort;
    private final BloqueoObraPort obraPort;
    private final AuditoriaEventoPort auditoriaPort;
    private final Clock clock;

    public GestionarDependencia(DependenciaPartidaPort dependenciaPort,
                                PartidaPort partidaPort,
                                BloqueoObraPort obraPort,
                                AuditoriaEventoPort auditoriaPort,
                                Clock clock) {
        this.dependenciaPort = dependenciaPort;
        this.partidaPort = partidaPort;
        this.obraPort = obraPort;
        this.auditoriaPort = auditoriaPort;
        this.clock = clock;
    }

    @Override
    public List<PartidaDependencia> listarPorObra(UsuarioSesion actor, Integer idObra) {
        PoliticaAcceso.verificar(actor, PoliticaAcceso.Permiso.VER_PARTIDAS);
        if (idObra == null || idObra <= 0) {
            throw new ReglaNegocioException("Selecciona una obra válida.");
        }
        return dependenciaPort.findActivasByObra(idObra);
    }

    @Override
    public List<PartidaDependencia> listarPorPartida(UsuarioSesion actor, Integer idPartida) {
        PoliticaAcceso.verificar(actor, PoliticaAcceso.Permiso.VER_PARTIDAS);
        if (idPartida == null || idPartida <= 0) {
            throw new ReglaNegocioException("Selecciona una partida válida.");
        }
        partidaPort.findById(idPartida)
                .filter(Partida::isActivo)
                .orElseThrow(() -> new RecursoNoEncontradoException("No se encontró la partida."));
        return dependenciaPort.findActivasByPartida(idPartida);
    }

    @Override
    public PartidaDependencia crear(UsuarioSesion actor, Integer idObra, Integer idPartidaOrigen,
                                    Integer idPartidaDestino, TipoDependencia tipo, Integer desfaseDias) {
        PoliticaAcceso.verificar(actor, PoliticaAcceso.Permiso.GESTIONAR_PARTIDAS);
        if (idObra == null || idObra <= 0 || idPartidaOrigen == null || idPartidaDestino == null) {
            throw new ReglaNegocioException("Selecciona una obra y dos partidas válidas.");
        }
        if (tipo == null) {
            throw new ReglaNegocioException("Indica el tipo de dependencia (FS, SS, FF o SF).");
        }
        if (idPartidaOrigen.equals(idPartidaDestino)) {
            throw new ReglaNegocioException("Una partida no puede depender de sí misma.");
        }

        Obra obra = obraPort.findByIdParaActualizar(idObra)
                .filter(Obra::isOperable)
                .orElseThrow(() -> new ReglaNegocioException("La obra está cerrada o inactiva."));

        Partida origen = partidaPort.findById(idPartidaOrigen)
                .filter(Partida::isActivo)
                .orElseThrow(() -> new RecursoNoEncontradoException("No se encontró la partida predecesora."));
        Partida destino = partidaPort.findById(idPartidaDestino)
                .filter(Partida::isActivo)
                .orElseThrow(() -> new RecursoNoEncontradoException("No se encontró la partida sucesora."));

        if (!obra.getIdObra().equals(origen.getIdObra()) || !obra.getIdObra().equals(destino.getIdObra())) {
            throw new ReglaNegocioException("Ambas partidas deben pertenecer a la misma obra.");
        }
        if (origen.getFechaInicioPlan() == null || origen.getFechaFinPlan() == null
                || destino.getFechaInicioPlan() == null || destino.getFechaFinPlan() == null) {
            throw new ReglaNegocioException("Ambas partidas deben tener fechas planificadas para crear una dependencia.");
        }
        if (dependenciaPort.existeActiva(idPartidaOrigen, idPartidaDestino)) {
            throw new ReglaNegocioException("Ya existe una dependencia activa entre esas dos partidas.");
        }

        int lag = desfaseDias == null ? 0 : desfaseDias;
        PartidaDependencia nueva = new PartidaDependencia(
                null, idObra, idPartidaOrigen, idPartidaDestino, tipo, lag, true, null);

        List<PartidaDependencia> existentes = dependenciaPort.findActivasByObra(idObra);
        CalculoRutaCritica.validarSinCiclos(existentes, nueva);

        PartidaDependencia guardada = dependenciaPort.guardar(nueva);
        recalcularCriticidadObra(obra);

        if (auditoriaPort != null) {
            auditoriaPort.registrar(AuditoriaEvento.crear(
                    clock, actor, "CREAR_DEPENDENCIA_PARTIDA", "partida_dependencia",
                    String.valueOf(guardada.getIdDependencia()), "EXITO",
                    "Obra " + idObra + ": " + idPartidaOrigen + " -> " + idPartidaDestino
                            + " (" + tipo.name() + (lag >= 0 ? "+" + lag : lag) + ")"));
        }
        return guardada;
    }

    @Override
    public void eliminar(UsuarioSesion actor, Integer idDependencia) {
        PoliticaAcceso.verificar(actor, PoliticaAcceso.Permiso.GESTIONAR_PARTIDAS);
        if (idDependencia == null || idDependencia <= 0) {
            throw new ReglaNegocioException("Selecciona una dependencia válida.");
        }
        PartidaDependencia existente = dependenciaPort.findById(idDependencia)
                .filter(PartidaDependencia::isActivo)
                .orElseThrow(() -> new RecursoNoEncontradoException("No se encontró la dependencia."));

        Obra obra = obraPort.findByIdParaActualizar(existente.getIdObra())
                .filter(Obra::isOperable)
                .orElseThrow(() -> new ReglaNegocioException("La obra está cerrada o inactiva."));

        dependenciaPort.desactivar(idDependencia);
        recalcularCriticidadObra(obra);

        if (auditoriaPort != null) {
            auditoriaPort.registrar(AuditoriaEvento.crear(
                    clock, actor, "ELIMINAR_DEPENDENCIA_PARTIDA", "partida_dependencia",
                    String.valueOf(idDependencia), "EXITO",
                    "Obra " + obra.getIdObra() + ": eliminada dependencia "
                            + existente.getIdPartidaOrigen() + " -> " + existente.getIdPartidaDestino()));
        }
    }

    private void recalcularCriticidadObra(Obra obra) {
        List<Partida> partidas = partidaPort.findActivasByObra(obra.getIdObra());
        List<PartidaDependencia> dependencias = dependenciaPort.findActivasByObra(obra.getIdObra());
        var resultado = CalculoRutaCritica.calcular(obra.getFechaFinPlan(), partidas, dependencias, Map.of());
        for (Partida p : partidas) {
            var nodo = resultado.nodos().get(p.getIdPartida());
            boolean criticaCpm = nodo != null && nodo.critica();
            if (p.isCritica() != criticaCpm) {
                p.setCritica(criticaCpm);
                partidaPort.guardar(p);
            }
        }
    }
}
