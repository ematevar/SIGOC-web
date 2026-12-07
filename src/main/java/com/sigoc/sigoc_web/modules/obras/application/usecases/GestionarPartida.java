package com.sigoc.sigoc_web.modules.obras.application.usecases;

import com.sigoc.sigoc_web.shared.kernel.exceptions.RecursoNoEncontradoException;
import com.sigoc.sigoc_web.shared.kernel.exceptions.ReglaNegocioException;
import com.sigoc.sigoc_web.modules.obras.domain.models.Obra;
import com.sigoc.sigoc_web.modules.obras.domain.models.Partida;
import com.sigoc.sigoc_web.modules.obras.domain.models.PartidaDependencia;
import com.sigoc.sigoc_web.modules.obras.domain.models.PartidaMaterial;
import com.sigoc.sigoc_web.domain.models.UsuarioSesion;
import com.sigoc.sigoc_web.modules.obras.domain.ports.in.GestionarPartidaUseCase;
import com.sigoc.sigoc_web.modules.obras.domain.ports.out.BloqueoObraPort;
import com.sigoc.sigoc_web.modules.obras.domain.ports.out.DependenciaPartidaPort;
import com.sigoc.sigoc_web.modules.obras.domain.ports.out.PartidaMaterialPort;
import com.sigoc.sigoc_web.modules.obras.domain.ports.out.PartidaPort;
import com.sigoc.sigoc_web.modules.obras.domain.services.CalculoRutaCritica;
import com.sigoc.sigoc_web.modules.obras.api.spi.ConsultaMaterialPresupuestable;
import com.sigoc.sigoc_web.modules.obras.api.spi.ConsultaDependenciasPartida;
import com.sigoc.sigoc_web.support.autorizacion.api.PoliticaAcceso;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import com.sigoc.sigoc_web.support.auditoria.api.AuditoriaEvento;
import com.sigoc.sigoc_web.support.auditoria.api.AuditoriaEventoPort;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * CU-04: Gestión de partidas presupuestales y materiales asignados por partida.
 */
public class GestionarPartida implements GestionarPartidaUseCase {

    private static final BigDecimal CIEN = new BigDecimal("100.00");
    private static final BigDecimal PESO_MIN = new BigDecimal("0.01");

    private final PartidaPort partidaPort;
    private final ConsultaMaterialPresupuestable materialPresupuestable;
    private final ConsultaDependenciasPartida dependencias;
    private final BloqueoObraPort obraPort;
    private final PartidaMaterialPort partidaMaterialPort;
    private final DependenciaPartidaPort dependenciaPort;
    private final AuditoriaEventoPort auditoriaPort;
    private final Clock clock;

    public GestionarPartida(PartidaPort partidaPort, BloqueoObraPort obraPort, PartidaMaterialPort partidaMaterialPort, ConsultaDependenciasPartida dependencias, ConsultaMaterialPresupuestable materialPresupuestable) {
        this(partidaPort, obraPort, partidaMaterialPort, dependencias, materialPresupuestable, null, null, Clock.systemDefaultZone());
    }

    public GestionarPartida(PartidaPort partidaPort, BloqueoObraPort obraPort, PartidaMaterialPort partidaMaterialPort,
                           ConsultaDependenciasPartida dependencias, ConsultaMaterialPresupuestable materialPresupuestable,
                           AuditoriaEventoPort auditoriaPort, Clock clock) {
        this(partidaPort, obraPort, partidaMaterialPort, dependencias, materialPresupuestable, null, auditoriaPort, clock);
    }

    public GestionarPartida(PartidaPort partidaPort, BloqueoObraPort obraPort, PartidaMaterialPort partidaMaterialPort,
                           ConsultaDependenciasPartida dependencias, ConsultaMaterialPresupuestable materialPresupuestable,
                           DependenciaPartidaPort dependenciaPort, AuditoriaEventoPort auditoriaPort, Clock clock) {
        this.partidaPort = partidaPort;
        this.materialPresupuestable = materialPresupuestable;
        this.dependencias = dependencias;
        this.obraPort = obraPort;
        this.partidaMaterialPort = partidaMaterialPort;
        this.dependenciaPort = dependenciaPort;
        this.auditoriaPort = auditoriaPort;
        this.clock = clock;
    }

    @Override
    public List<Partida> listar(UsuarioSesion actor, Integer idObra) {
        PoliticaAcceso.verificar(actor, PoliticaAcceso.Permiso.VER_PARTIDAS);
        return idObra != null ? partidaPort.findActivasByObra(idObra) : partidaPort.findAllActivas();
    }

    @Override
    public Partida guardar(UsuarioSesion actor, Integer idPartida, Integer idObra,
                           String nombre, String unidadMedida,
                           BigDecimal metradoPlanificado, BigDecimal pesoPresupuestal) {
        PoliticaAcceso.verificar(actor, PoliticaAcceso.Permiso.GESTIONAR_PARTIDAS);
        if (idObra == null || idObra <= 0) {
            throw new ReglaNegocioException("El campo id_obra debe ser mayor que cero.");
        }
        Obra obra = obraPort.findByIdParaActualizar(idObra).orElse(null);
        if (obra == null || !obra.isOperable()) {
            throw new ReglaNegocioException("Solo se pueden registrar o editar partidas en una obra activa (RF-04).");
        }
        if (nombre == null || nombre.isBlank()) {
            throw new ReglaNegocioException("Completa el campo obligatorio: nombre.");
        }
        if (unidadMedida == null || unidadMedida.isBlank()) {
            throw new ReglaNegocioException("Completa el campo obligatorio: unidad_medida.");
        }
        BigDecimal metradoBd = metradoPlanificado == null
                ? null
                : metradoPlanificado.setScale(2, RoundingMode.HALF_UP);
        if (metradoBd == null || metradoBd.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ReglaNegocioException("El campo metrado_planificado debe ser mayor que cero.");
        }
        if (pesoPresupuestal == null) {
            throw new ReglaNegocioException("El campo peso_presupuestal es obligatorio.");
        }
        BigDecimal peso = pesoPresupuestal.setScale(2, RoundingMode.HALF_UP);
        if (peso.compareTo(PESO_MIN) < 0 || peso.compareTo(CIEN) > 0) {
            throw new ReglaNegocioException("El campo peso_presupuestal debe estar entre 0.01 y 100.0.");
        }

        Partida partida;
        if (idPartida != null) {
            partida = partidaPort.findById(idPartida)
                    .filter(Partida::isActivo)
                    .orElseThrow(() -> new RecursoNoEncontradoException("No se encontró la partida."));
            if (!idObra.equals(partida.getIdObra())) exigirObraOperable(partida.getIdObra());
            if (dependencias.tieneMovimientos(idPartida)) {
                if (metradoBd.compareTo(partida.getMetradoPlanificado()) != 0) {
                    throw new ReglaNegocioException("No puedes cambiar el metrado planificado de una partida con movimientos; alteraría la base del avance acumulado.");
                }
                if (!idObra.equals(partida.getIdObra())) {
                    throw new ReglaNegocioException(
                            "No puedes mover una partida con avances, consumos o producción a otra obra.");
                }
                if (!unidadMedida.trim().equalsIgnoreCase(partida.getUnidadMedida().trim())) {
                    throw new ReglaNegocioException(
                            "No puedes cambiar la unidad de medida de una partida que ya registra movimientos.");
                }
            }
        } else {
            partida = new Partida();
            partida.setActivo(true);
        }

        BigDecimal sumaExistente = partidaPort.sumaPesosActivos(idObra, idPartida);
        if (sumaExistente.add(peso).compareTo(CIEN) > 0) {
            BigDecimal disponible = CIEN.subtract(sumaExistente).max(BigDecimal.ZERO);
            throw new ReglaNegocioException(String.format(Locale.US,
                    "La suma de pesos presupuestales de la obra no puede superar el 100 %% (RF-04). Acumulado actual: %.2f %%, disponible: %.2f %%.",
                    sumaExistente.doubleValue(), disponible.doubleValue()));
        }

        partida.setIdObra(idObra);
        partida.setNombre(nombre.trim());
        partida.setUnidadMedida(unidadMedida.trim());
        partida.setMetradoPlanificado(metradoBd);
        partida.setPesoPresupuestal(peso);
        validarProgramacion(obra, partida.getFechaInicioPlan(), partida.getFechaFinPlan());
        return partidaPort.guardar(partida);
    }

    @Override
    public Partida programar(UsuarioSesion actor, Integer idPartida, Integer idObra, LocalDate inicio, LocalDate fin) {
        return programar(actor,idPartida,idObra,inicio,fin,null);
    }
    @Override
    public Partida programar(UsuarioSesion actor, Integer idPartida, Integer idObra, LocalDate inicio, LocalDate fin, Boolean critica) {
        PoliticaAcceso.verificar(actor, PoliticaAcceso.Permiso.GESTIONAR_PARTIDAS);
        if (idObra == null || idPartida == null) throw new ReglaNegocioException("Selecciona una obra y una partida válidas.");
        Obra obra = obraPort.findByIdParaActualizar(idObra)
                .filter(Obra::isOperable)
                .orElseThrow(() -> new ReglaNegocioException("La obra está cerrada o inactiva."));
        // El bloqueo de obra precede a la primera lectura de la partida (también en REPEATABLE READ).
        Partida partida = partidaPort.findById(idPartida).filter(Partida::isActivo)
                .orElseThrow(() -> new RecursoNoEncontradoException("No se encontró la partida."));
        if (!obra.getIdObra().equals(partida.getIdObra())) {
            throw new ReglaNegocioException("La partida cambió de obra. Vuelve a cargar el cronograma.");
        }
        validarProgramacion(obra, inicio, fin);
        if (inicio == null && dependenciaPort != null && dependenciaPort.tieneDependenciasActivas(idPartida)) {
            throw new ReglaNegocioException("No puedes retirar las fechas de una partida que tiene dependencias activas.");
        }
        // El parámetro manual critica se ignora: la criticidad se calcula automáticamente mediante CPM.
        boolean criticaAnterior = partida.isCritica();
        String anterior = partida.getFechaInicioPlan() + " / " + partida.getFechaFinPlan();
        partida.setFechaInicioPlan(inicio);
        partida.setFechaFinPlan(fin);
        Partida guardada = partidaPort.guardar(partida);

        List<Partida> partidasObra = partidaPort.findActivasByObra(obra.getIdObra());
        List<PartidaDependencia> depsObra = dependenciaPort == null ? List.of() : dependenciaPort.findActivasByObra(obra.getIdObra());
        var cpm = CalculoRutaCritica.calcular(obra.getFechaFinPlan(), partidasObra, depsObra, Map.of());
        for (Partida p : partidasObra) {
            var nodo = cpm.nodos().get(p.getIdPartida());
            boolean criticaCpm = nodo != null && nodo.critica();
            if (p.isCritica() != criticaCpm) {
                p.setCritica(criticaCpm);
                Partida actualizada = partidaPort.guardar(p);
                if (actualizada.getIdPartida().equals(guardada.getIdPartida())) {
                    guardada = actualizada;
                }
            } else if (p.getIdPartida().equals(guardada.getIdPartida())) {
                guardada.setCritica(criticaCpm);
            }
        }

        if (auditoriaPort != null) {
            auditoriaPort.registrar(AuditoriaEvento.crear(clock, actor, "PROGRAMAR_PARTIDA", "partida",
                    String.valueOf(idPartida), "EXITO", "Obra " + obra.getIdObra() + ": "
                    + anterior + " -> " + inicio + " / " + fin + "; crítica CPM " + criticaAnterior + " -> " + guardada.isCritica()));
        }
        return guardada;
    }

    private void validarProgramacion(Obra obra, LocalDate inicio, LocalDate fin) {
        if (inicio == null && fin == null) return;
        if (inicio == null || fin == null || fin.isBefore(inicio)) {
            throw new ReglaNegocioException("Indica ambas fechas; el fin no puede ser anterior al inicio.");
        }
        if (inicio.isBefore(obra.getFechaInicioPlan()) || fin.isAfter(obra.getFechaFinPlan())) {
            throw new ReglaNegocioException("La programación de la partida debe estar dentro del período de la obra.");
        }
    }

    @Override
    public void eliminar(UsuarioSesion actor, Integer idPartida) {
        PoliticaAcceso.verificar(actor, PoliticaAcceso.Permiso.GESTIONAR_PARTIDAS);
        if (idPartida == null || idPartida <= 0) {
            throw new ReglaNegocioException("Selecciona una partida válida.");
        }
        Partida existente = partidaPort.findById(idPartida)
                .filter(Partida::isActivo)
                .orElseThrow(() -> new RecursoNoEncontradoException("No se encontró la partida."));
        exigirObraOperable(existente.getIdObra());
        if (dependencias.tieneMovimientos(idPartida)) {
            throw new ReglaNegocioException(
                    "No se puede eliminar una partida que ya registra avances, consumos o producción.");
        }
        if (dependenciaPort != null && dependenciaPort.tieneDependenciasActivas(idPartida)) {
            throw new ReglaNegocioException(
                    "No se puede eliminar una partida que tiene dependencias activas en el cronograma.");
        }
        partidaPort.desactivar(idPartida);
    }

    @Override
    public List<PartidaMaterial> listarMateriales(UsuarioSesion actor, Integer idPartida) {
        PoliticaAcceso.verificar(actor, PoliticaAcceso.Permiso.VER_PARTIDAS);
        partidaPort.findById(idPartida)
                .filter(Partida::isActivo)
                .orElseThrow(() -> new RecursoNoEncontradoException("No se encontró la partida."));
        return partidaMaterialPort.findActivosByPartida(idPartida);
    }

    @Override
    public PartidaMaterial asignarMaterial(UsuarioSesion actor, Integer idPartida,
                                           Integer idMaterial, BigDecimal cantidadPresupuestada) {
        PoliticaAcceso.verificar(actor, PoliticaAcceso.Permiso.GESTIONAR_PARTIDAS);
        if (idPartida == null || idPartida <= 0 || idMaterial == null || idMaterial <= 0) {
            throw new ReglaNegocioException("Selecciona una partida y un material válidos.");
        }
        BigDecimal cantBd = cantidadPresupuestada == null
                ? null
                : cantidadPresupuestada.setScale(2, RoundingMode.HALF_UP);
        if (cantBd == null || cantBd.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ReglaNegocioException("La cantidad presupuestada debe ser mayor que cero.");
        }
        Partida partida = partidaPort.findById(idPartida)
                .filter(Partida::isActivo)
                .orElseThrow(() -> new RecursoNoEncontradoException("No se encontró la partida."));
        Obra obra = obraPort.findByIdParaActualizar(partida.getIdObra()).orElse(null);
        if (obra == null || !obra.isOperable()) {
            throw new ReglaNegocioException("Solo se puede presupuestar materiales en partidas de una obra activa.");
        }
        if (!materialPresupuestable.existeMaterialActivo(idMaterial)) {
            throw new RecursoNoEncontradoException("El material indicado no existe o está inactivo.");
        }
        return partidaMaterialPort.guardarOActualizar(idPartida, idMaterial, cantBd);
    }

    @Override
    public void eliminarMaterial(UsuarioSesion actor, Integer idPartidaMaterial) {
        PoliticaAcceso.verificar(actor, PoliticaAcceso.Permiso.GESTIONAR_PARTIDAS);
        if (idPartidaMaterial == null || idPartidaMaterial <= 0) {
            throw new ReglaNegocioException("Selecciona un registro válido.");
        }
        PartidaMaterial existente = partidaMaterialPort.findById(idPartidaMaterial)
                .filter(PartidaMaterial::isActivo)
                .orElseThrow(() -> new RecursoNoEncontradoException("No se encontró el material presupuestado."));
        Partida padre = partidaPort.findById(existente.getIdPartida())
                .filter(Partida::isActivo).orElseThrow(() -> new RecursoNoEncontradoException("No se encontró la partida."));
        exigirObraOperable(padre.getIdObra());
        partidaMaterialPort.desactivar(idPartidaMaterial);
    }
    private void exigirObraOperable(Integer idObra) {
        Obra obra = obraPort.findByIdParaActualizar(idObra).orElse(null);
        if (obra == null || !obra.isOperable()) throw new ReglaNegocioException("La obra está cerrada o inactiva.");
    }
}
