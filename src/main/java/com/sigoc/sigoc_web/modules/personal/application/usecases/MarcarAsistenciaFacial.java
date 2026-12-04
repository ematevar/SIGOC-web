package com.sigoc.sigoc_web.modules.personal.application.usecases;

import com.sigoc.sigoc_web.domain.models.UsuarioSesion;
import com.sigoc.sigoc_web.modules.obras.api.BloqueoObrasApi;
import com.sigoc.sigoc_web.modules.obras.api.ObraVista;
import com.sigoc.sigoc_web.modules.personal.domain.models.*;
import com.sigoc.sigoc_web.modules.personal.domain.ports.in.MarcarAsistenciaFacialUseCase;
import com.sigoc.sigoc_web.modules.personal.domain.ports.out.*;
import com.sigoc.sigoc_web.modules.personal.domain.services.EvaluadorPruebaVida;
import com.sigoc.sigoc_web.modules.personal.domain.services.IdentificadorFacial;
import com.sigoc.sigoc_web.shared.kernel.exceptions.MarcacionFacialRechazadaException;
import com.sigoc.sigoc_web.shared.kernel.exceptions.ReglaNegocioException;
import com.sigoc.sigoc_web.shared.kernel.exceptions.ServicioNoDisponibleException;
import com.sigoc.sigoc_web.support.auditoria.api.AuditoriaEvento;
import com.sigoc.sigoc_web.support.auditoria.api.AuditoriaEventoPort;
import com.sigoc.sigoc_web.support.autorizacion.api.PoliticaAcceso;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Marcación de entrada y salida por reconocimiento facial con prueba de vida.
 * La fecha y la hora son siempre las del servidor.
 */
public class MarcarAsistenciaFacial implements MarcarAsistenciaFacialUseCase {

    static final Duration VIGENCIA_RETO = Duration.ofSeconds(45);
    static final int CAPTURAS_MAXIMAS = 8;

    private final PlantillaFacialPort plantillaPort;
    private final EmpleadoPort empleadoPort;
    private final AsistenciaPort asistenciaPort;
    private final BloqueoObrasApi obraPort;
    private final MotorReconocimientoFacialPort motor;
    private final RetoVidaPort retoPort;
    private final AuditoriaEventoPort auditoriaPort;
    private final Clock clock;
    private final EvaluadorPruebaVida evaluador;
    private final IdentificadorFacial identificador;
    private final SecureRandom aleatorio = new SecureRandom();

    public MarcarAsistenciaFacial(PlantillaFacialPort plantillaPort, EmpleadoPort empleadoPort,
                                  AsistenciaPort asistenciaPort, BloqueoObrasApi obraPort,
                                  MotorReconocimientoFacialPort motor, RetoVidaPort retoPort,
                                  AuditoriaEventoPort auditoriaPort, Clock clock, UmbralesBiometricos umbrales) {
        this.plantillaPort = plantillaPort;
        this.empleadoPort = empleadoPort;
        this.asistenciaPort = asistenciaPort;
        this.obraPort = obraPort;
        this.motor = motor;
        this.retoPort = retoPort;
        this.auditoriaPort = auditoriaPort;
        this.clock = clock;
        this.evaluador = new EvaluadorPruebaVida(umbrales);
        this.identificador = new IdentificadorFacial(umbrales);
    }

    @Override
    public RetoVida emitirReto(UsuarioSesion actor) {
        PoliticaAcceso.verificar(actor, PoliticaAcceso.Permiso.MARCAR_ASISTENCIA_FACIAL);
        verificarMotor();
        List<PasoVida> movimientos = new ArrayList<>(List.of(
                PasoVida.GIRO_IZQUIERDA, PasoVida.GIRO_DERECHA, PasoVida.INCLINAR_ARRIBA));
        Collections.shuffle(movimientos, aleatorio);
        RetoVida reto = new RetoVida(UUID.randomUUID().toString(),
                List.of(PasoVida.FRENTE, movimientos.get(0), movimientos.get(1)),
                actor.idUsuario(), clock.instant().plus(VIGENCIA_RETO));
        retoPort.guardar(reto);
        return reto;
    }

    @Override
    public ResultadoMarcacionFacial marcar(UsuarioSesion actor, String idReto, Integer idObra, TipoMarcacion tipo,
                                           List<CapturaFacial> capturas, Integer idEmpleadoConfirmado) {
        PoliticaAcceso.verificar(actor, PoliticaAcceso.Permiso.MARCAR_ASISTENCIA_FACIAL);
        if (idReto == null || idReto.isBlank() || idObra == null || idObra <= 0 || tipo == null
                || capturas == null || capturas.isEmpty() || capturas.size() > CAPTURAS_MAXIMAS
                || capturas.stream().anyMatch(c -> c == null || c.paso() == null || c.imagen() == null)) {
            throw new ReglaNegocioException("Datos de marcación facial inválidos.");
        }
        verificarMotor();
        RetoVida reto = retoPort.consumir(idReto)
                .filter(r -> r.idUsuario().equals(actor.idUsuario()))
                .orElseThrow(() -> rechazo(actor, idObra,
                        "El reto expiró o ya fue usado. Inicia la marcación nuevamente."));

        LocalDate hoy = LocalDate.now(clock);
        ObraVista obra = obraPort.findByIdParaActualizar(idObra).orElse(null);
        if (obra == null || !obra.isOperable()) {
            throw rechazo(actor, idObra, "La obra seleccionada no existe o no se encuentra activa.");
        }
        if (asistenciaPort.estaEnPeriodoCerrado(idObra, hoy)) {
            throw rechazo(actor, idObra,
                    "No se puede registrar ni modificar asistencia en un periodo de planilla ya cerrado (RF-14).");
        }

        List<List<DeteccionRostro>> fotogramas = analizar(actor, idObra, reto, capturas);
        ResultadoPruebaVida vida = evaluador.evaluar(reto, fotogramas, clock.instant());
        if (!vida.superada()) {
            throw rechazo(actor, idObra, vida.motivo());
        }

        EmbeddingFacial sonda = EmbeddingFacial.promedio(
                fotogramas.getFirst().stream().map(DeteccionRostro::embedding).toList());
        Map<Integer, Empleado> activos = empleadoPort.findAllActivos().stream()
                .collect(Collectors.toMap(Empleado::getIdEmpleado, Function.identity()));
        List<PlantillaFacial> plantillas = plantillaPort.findAllActivas().stream()
                .filter(p -> p.modelo().equals(motor.modelo()) && activos.containsKey(p.idEmpleado()))
                .toList();
        Coincidencia coincidencia = (idEmpleadoConfirmado == null
                ? identificador.identificar(sonda, plantillas)
                : identificador.verificar(sonda, idEmpleadoConfirmado, plantillas))
                .orElse(null);

        if (coincidencia == null || coincidencia.clasificacion() == ClasificacionCoincidencia.RECHAZADO) {
            auditar(actor, "MARCACION_FACIAL_RECHAZADA", "asistencia", "obra:" + idObra, "RECHAZADO",
                    "Rostro no reconocido");
            return new ResultadoMarcacionFacial(null, null,
                    coincidencia == null ? 0 : coincidencia.similitud(), ClasificacionCoincidencia.RECHAZADO);
        }
        Empleado empleado = activos.get(coincidencia.idEmpleado());
        ReglasVigenciaAsistencia.verificar(empleado, obra, hoy);
        // En 1:N una duda exige que el residente confirme; en 1:1 su confirmación es el segundo factor.
        if (coincidencia.clasificacion() == ClasificacionCoincidencia.DUDOSO && idEmpleadoConfirmado == null) {
            return new ResultadoMarcacionFacial(null, empleado, coincidencia.similitud(),
                    ClasificacionCoincidencia.DUDOSO);
        }

        BigDecimal confianza = BigDecimal.valueOf(coincidencia.similitud()).setScale(4, RoundingMode.HALF_UP);
        Asistencia asistencia = registrar(actor, empleado.getIdEmpleado(), idObra, hoy, tipo, confianza);
        auditar(actor, "MARCACION_FACIAL", "asistencia", String.valueOf(asistencia.getIdAsistencia()), "EXITO",
                tipo + " de empleado " + empleado.getIdEmpleado() + " en obra " + idObra
                        + (idEmpleadoConfirmado != null ? " (confirmada 1:1)" : ""));
        return new ResultadoMarcacionFacial(asistencia, empleado, coincidencia.similitud(),
                coincidencia.clasificacion());
    }

    /** Detecciones agrupadas en el orden de los pasos del reto. */
    private List<List<DeteccionRostro>> analizar(UsuarioSesion actor, Integer idObra, RetoVida reto,
                                                 List<CapturaFacial> capturas) {
        if (capturas.stream().anyMatch(c -> !reto.pasos().contains(c.paso()))
                || reto.pasos().stream().anyMatch(p -> capturas.stream().noneMatch(c -> c.paso() == p))) {
            throw rechazo(actor, idObra, "Las capturas no corresponden a la secuencia solicitada.");
        }
        List<List<DeteccionRostro>> porPaso = new ArrayList<>();
        for (PasoVida paso : reto.pasos()) {
            List<DeteccionRostro> detecciones = new ArrayList<>();
            for (CapturaFacial captura : capturas) {
                if (captura.paso() == paso) {
                    detecciones.add(motor.analizar(captura.imagen()).orElseThrow(() -> rechazo(actor, idObra,
                            "Cada captura debe mostrar un único rostro, completo y bien iluminado.")));
                }
            }
            porPaso.add(detecciones);
        }
        return porPaso;
    }

    private Asistencia registrar(UsuarioSesion actor, Integer idEmpleado, Integer idObra, LocalDate hoy,
                                 TipoMarcacion tipo, BigDecimal confianza) {
        LocalTime ahora = LocalTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
        Asistencia existente = asistenciaPort.findActivaByEmpleadoObraYFecha(idEmpleado, idObra, hoy).orElse(null);
        if (tipo == TipoMarcacion.ENTRADA) {
            if (existente != null) {
                throw rechazo(actor, idObra,
                        "Ya existe asistencia registrada para este trabajador, obra y fecha (RF-11).");
            }
            Asistencia nueva = new Asistencia(null, idEmpleado, idObra, hoy, ahora, null, "PRESENTE", true, null);
            nueva.setMetodoEntrada(MetodoMarcacion.FACIAL);
            nueva.setConfianzaEntrada(confianza);
            return asistenciaPort.guardar(nueva);
        }
        if (existente == null || !existente.esAsistenciaValida() || existente.getHoraEntrada() == null) {
            throw rechazo(actor, idObra, "No hay una entrada registrada hoy para este trabajador en la obra.");
        }
        if (existente.getHoraSalida() != null) {
            throw rechazo(actor, idObra, "La salida de este trabajador ya está registrada.");
        }
        if (!ahora.isAfter(existente.getHoraEntrada())) {
            throw rechazo(actor, idObra, "La hora de salida debe ser posterior a la hora de entrada (RF-11).");
        }
        existente.setHoraSalida(ahora);
        existente.setMetodoSalida(MetodoMarcacion.FACIAL);
        existente.setConfianzaSalida(confianza);
        return asistenciaPort.guardar(existente);
    }

    private void verificarMotor() {
        if (!motor.disponible()) {
            throw new ServicioNoDisponibleException("Motor biométrico no disponible.");
        }
    }

    private MarcacionFacialRechazadaException rechazo(UsuarioSesion actor, Integer idObra, String motivo) {
        auditar(actor, "MARCACION_FACIAL_RECHAZADA", "asistencia", "obra:" + idObra, "RECHAZADO", motivo);
        return new MarcacionFacialRechazadaException(motivo);
    }

    private void auditar(UsuarioSesion actor, String accion, String entidad, String idEntidad,
                         String resultado, String detalle) {
        auditoriaPort.registrar(AuditoriaEvento.crear(clock, actor, accion, entidad, idEntidad, resultado, detalle));
    }
}
