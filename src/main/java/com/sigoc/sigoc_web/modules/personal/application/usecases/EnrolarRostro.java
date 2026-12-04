package com.sigoc.sigoc_web.modules.personal.application.usecases;

import com.sigoc.sigoc_web.domain.models.UsuarioSesion;
import com.sigoc.sigoc_web.modules.personal.domain.models.*;
import com.sigoc.sigoc_web.modules.personal.domain.ports.in.EnrolarRostroUseCase;
import com.sigoc.sigoc_web.modules.personal.domain.ports.out.EmpleadoPort;
import com.sigoc.sigoc_web.modules.personal.domain.ports.out.MotorReconocimientoFacialPort;
import com.sigoc.sigoc_web.modules.personal.domain.ports.out.PlantillaFacialPort;
import com.sigoc.sigoc_web.modules.personal.domain.services.EvaluadorPruebaVida;
import com.sigoc.sigoc_web.modules.personal.domain.services.IdentificadorFacial;
import com.sigoc.sigoc_web.shared.kernel.exceptions.RecursoNoEncontradoException;
import com.sigoc.sigoc_web.shared.kernel.exceptions.ReglaNegocioException;
import com.sigoc.sigoc_web.shared.kernel.exceptions.ServicioNoDisponibleException;
import com.sigoc.sigoc_web.support.auditoria.api.AuditoriaEvento;
import com.sigoc.sigoc_web.support.auditoria.api.AuditoriaEventoPort;
import com.sigoc.sigoc_web.support.autorizacion.api.PoliticaAcceso;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Enrolamiento y revocación de la plantilla facial. Las imágenes solo se usan en memoria:
 * ni se guardan ni se registran.
 */
public class EnrolarRostro implements EnrolarRostroUseCase {

    static final int CAPTURAS_MAXIMAS = 8;

    private final PlantillaFacialPort plantillaPort;
    private final EmpleadoPort empleadoPort;
    private final MotorReconocimientoFacialPort motor;
    private final AuditoriaEventoPort auditoriaPort;
    private final Clock clock;
    private final EvaluadorPruebaVida evaluador;
    private final IdentificadorFacial identificador;

    public EnrolarRostro(PlantillaFacialPort plantillaPort, EmpleadoPort empleadoPort,
                         MotorReconocimientoFacialPort motor, AuditoriaEventoPort auditoriaPort,
                         Clock clock, UmbralesBiometricos umbrales) {
        this.plantillaPort = plantillaPort;
        this.empleadoPort = empleadoPort;
        this.motor = motor;
        this.auditoriaPort = auditoriaPort;
        this.clock = clock;
        this.evaluador = new EvaluadorPruebaVida(umbrales);
        this.identificador = new IdentificadorFacial(umbrales);
    }

    @Override
    public List<EstadoEnrolamiento> estadoEnrolamiento(UsuarioSesion actor) {
        PoliticaAcceso.verificar(actor, PoliticaAcceso.Permiso.ENROLAR_ROSTRO);
        return plantillaPort.findAllActivas().stream().map(EnrolarRostro::estado).toList();
    }

    @Override
    public EstadoEnrolamiento enrolar(UsuarioSesion actor, Integer idEmpleado, boolean consentimiento,
                                      List<CapturaFacial> capturas) {
        PoliticaAcceso.verificar(actor, PoliticaAcceso.Permiso.ENROLAR_ROSTRO);
        if (!consentimiento) {
            throw new ReglaNegocioException("Se requiere el consentimiento del trabajador para registrar su rostro.");
        }
        if (capturas == null || capturas.size() < 2 || capturas.size() > CAPTURAS_MAXIMAS
                || capturas.stream().anyMatch(c -> c == null || c.paso() == null || c.imagen() == null)) {
            throw new ReglaNegocioException("Envía entre 2 y " + CAPTURAS_MAXIMAS + " capturas del rostro.");
        }
        if (capturas.getFirst().paso() != PasoVida.FRENTE) {
            throw new ReglaNegocioException("La primera captura debe ser de frente.");
        }
        Empleado empleado = idEmpleado == null ? null
                : empleadoPort.findById(idEmpleado).filter(Empleado::isActivo).orElse(null);
        if (empleado == null) {
            throw new ReglaNegocioException("El trabajador seleccionado no existe o está inactivo (RF-10).");
        }
        if (!motor.disponible()) {
            throw new ServicioNoDisponibleException("Motor biométrico no disponible.");
        }

        Map<PasoVida, List<DeteccionRostro>> porPaso = new LinkedHashMap<>();
        for (CapturaFacial captura : capturas) {
            DeteccionRostro deteccion = motor.analizar(captura.imagen()).orElseThrow(() -> new ReglaNegocioException(
                    "Cada captura debe mostrar un único rostro, completo y bien iluminado."));
            porPaso.computeIfAbsent(captura.paso(), p -> new ArrayList<>()).add(deteccion);
        }
        ResultadoPruebaVida vida = evaluador.evaluar(List.copyOf(porPaso.keySet()), List.copyOf(porPaso.values()));
        if (!vida.superada()) {
            throw new ReglaNegocioException(vida.motivo());
        }

        List<DeteccionRostro> frontales = porPaso.get(PasoVida.FRENTE);
        EmbeddingFacial embedding = EmbeddingFacial.promedio(
                frontales.stream().map(DeteccionRostro::embedding).toList());
        double calidad = Math.min(1, frontales.stream().mapToDouble(DeteccionRostro::puntaje).average().orElseThrow());

        Set<Integer> activos = new HashSet<>();
        empleadoPort.findAllActivos().forEach(e -> activos.add(e.getIdEmpleado()));
        List<PlantillaFacial> ajenas = plantillaPort.findAllActivas().stream()
                .filter(p -> !p.idEmpleado().equals(idEmpleado) && activos.contains(p.idEmpleado())
                        && p.modelo().equals(motor.modelo()))
                .toList();
        boolean repetido = identificador.identificar(embedding, ajenas)
                .map(c -> c.clasificacion() == ClasificacionCoincidencia.ACEPTADO)
                .orElse(false);
        if (repetido) {
            throw new ReglaNegocioException("Este rostro ya está registrado para otro trabajador.");
        }

        LocalDateTime ahora = LocalDateTime.now(clock);
        plantillaPort.desactivarPorEmpleado(idEmpleado, ahora);
        PlantillaFacial guardada = plantillaPort.guardar(new PlantillaFacial(
                null, idEmpleado, embedding, motor.modelo(), calidad, ahora, true));
        auditar(actor, "ENROLAMIENTO_FACIAL", idEmpleado, "Rostro registrado con consentimiento");
        return estado(guardada);
    }

    @Override
    public void revocar(UsuarioSesion actor, Integer idEmpleado) {
        PoliticaAcceso.verificar(actor, PoliticaAcceso.Permiso.ENROLAR_ROSTRO);
        if (idEmpleado == null || empleadoPort.findById(idEmpleado).isEmpty()) {
            throw new RecursoNoEncontradoException("No se encontró el trabajador.");
        }
        // No descifra nada: la revocación debe funcionar aunque falten el motor o la clave.
        plantillaPort.desactivarPorEmpleado(idEmpleado, LocalDateTime.now(clock));
        auditar(actor, "REVOCACION_FACIAL", idEmpleado, "Plantilla facial dada de baja y vector eliminado");
    }

    private void auditar(UsuarioSesion actor, String accion, Integer idEmpleado, String detalle) {
        auditoriaPort.registrar(AuditoriaEvento.crear(clock, actor, accion, "plantilla_facial",
                String.valueOf(idEmpleado), "EXITO", detalle));
    }

    private static EstadoEnrolamiento estado(PlantillaFacial p) {
        return new EstadoEnrolamiento(p.idEmpleado(), p.fechaConsentimiento(), p.calidad());
    }
}
