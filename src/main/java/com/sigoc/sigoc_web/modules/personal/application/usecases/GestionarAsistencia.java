package com.sigoc.sigoc_web.modules.personal.application.usecases;

import com.sigoc.sigoc_web.shared.kernel.exceptions.ReglaNegocioException;
import com.sigoc.sigoc_web.modules.personal.domain.models.Asistencia;
import com.sigoc.sigoc_web.modules.personal.domain.models.Empleado;
import com.sigoc.sigoc_web.modules.personal.domain.models.MetodoMarcacion;
import com.sigoc.sigoc_web.modules.obras.api.ObraVista;
import com.sigoc.sigoc_web.domain.models.UsuarioSesion;
import com.sigoc.sigoc_web.modules.personal.domain.ports.in.GestionarAsistenciaUseCase;
import com.sigoc.sigoc_web.modules.personal.domain.ports.out.AsistenciaPort;
import com.sigoc.sigoc_web.modules.personal.domain.ports.out.EmpleadoPort;
import com.sigoc.sigoc_web.modules.obras.api.BloqueoObrasApi;
import com.sigoc.sigoc_web.support.autorizacion.api.PoliticaAcceso;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * CU-11: Registro individual y en lote de asistencia diaria en obra.
 */
public class GestionarAsistencia implements GestionarAsistenciaUseCase {

    private final AsistenciaPort asistenciaPort;
    private final EmpleadoPort empleadoPort;
    private final BloqueoObrasApi obraPort;
    private final Clock clock;

    public GestionarAsistencia(AsistenciaPort asistenciaPort, EmpleadoPort empleadoPort,
                               BloqueoObrasApi obraPort, Clock clock) {
        this.asistenciaPort = asistenciaPort;
        this.empleadoPort = empleadoPort;
        this.obraPort = obraPort;
        this.clock = clock;
    }

    @Override
    public List<Asistencia> listar(UsuarioSesion actor, Integer idObra) {
        PoliticaAcceso.verificar(actor, PoliticaAcceso.Permiso.VER_ASISTENCIA);
        return idObra != null ? asistenciaPort.findActivasByObra(idObra) : asistenciaPort.findAllActivas();
    }

    @Override
    public Asistencia registrar(UsuarioSesion actor, Integer idEmpleado, Integer idObra,
                                LocalDate fecha, LocalTime horaEntrada, LocalTime horaSalida, String estado) {
        PoliticaAcceso.verificar(actor, PoliticaAcceso.Permiso.REGISTRAR_ASISTENCIA);
        if (idEmpleado == null || idEmpleado <= 0 || idObra == null || idObra <= 0
                || fecha == null || fecha.isAfter(LocalDate.now(clock))) {
            throw new ReglaNegocioException("Empleado, obra o fecha inválidos.");
        }
        if (estado == null || estado.isBlank()) {
            throw new ReglaNegocioException("Selecciona un estado de asistencia.");
        }
        String estNorm = estado.trim().toUpperCase();
        LocalTime entradaFinal;
        LocalTime salidaFinal;

        if (estNorm.equals("FALTA") || estNorm.equals("PERMISO")) {
            entradaFinal = null;
            salidaFinal = null;
        } else if (estNorm.equals("PRESENTE") || estNorm.equals("TARDANZA")) {
            if (horaEntrada == null) {
                throw new ReglaNegocioException("Registra la hora de entrada para el estado " + estNorm + ".");
            }
            if (horaSalida != null && !horaSalida.isAfter(horaEntrada)) {
                throw new ReglaNegocioException("La hora de salida debe ser posterior a la hora de entrada (RF-11).");
            }
            entradaFinal = horaEntrada;
            salidaFinal = horaSalida;
        } else {
            throw new ReglaNegocioException("Estado de asistencia no reconocido: " + estado);
        }

        ObraVista obra = obraPort.findByIdParaActualizar(idObra).orElse(null);
        if (obra == null || !obra.isOperable()) {
            throw new ReglaNegocioException("La obra seleccionada no existe o no se encuentra activa.");
        }
        Empleado empleado = empleadoPort.findById(idEmpleado).filter(Empleado::isActivo).orElse(null);
        if (empleado == null) {
            throw new ReglaNegocioException("El trabajador seleccionado no existe o está inactivo (RF-10).");
        }
        ReglasVigenciaAsistencia.verificar(empleado, obra, fecha);
        if (asistenciaPort.estaEnPeriodoCerrado(idObra, fecha)) {
            throw new ReglaNegocioException(
                    "No se puede registrar ni modificar asistencia en un periodo de planilla ya cerrado (RF-14).");
        }
        Asistencia existente = asistenciaPort.findActivaByEmpleadoObraYFecha(idEmpleado, idObra, fecha).orElse(null);
        if (existente != null) {
            if (!tieneMarcaFacial(existente)) {
                throw new ReglaNegocioException(
                        "Ya existe asistencia registrada para este trabajador, obra y fecha (RF-11).");
            }
            return corregirMarcaFacial(existente, entradaFinal, salidaFinal, estNorm);
        }

        Asistencia nueva = new Asistencia(null, idEmpleado, idObra, fecha, entradaFinal, salidaFinal,
                estNorm, true, null);
        return asistenciaPort.guardar(nueva);
    }

    private static boolean tieneMarcaFacial(Asistencia a) {
        return a.getMetodoEntrada() == MetodoMarcacion.FACIAL || a.getMetodoSalida() == MetodoMarcacion.FACIAL;
    }

    /** Edición manual de una marca facial: cada hora que cambia pasa a MANUAL y pierde su confianza. */
    private Asistencia corregirMarcaFacial(Asistencia a, LocalTime entrada, LocalTime salida, String estado) {
        if (!mismaHora(a.getHoraEntrada(), entrada)) {
            a.setHoraEntrada(entrada);
            a.setMetodoEntrada(MetodoMarcacion.MANUAL);
            a.setConfianzaEntrada(null);
        }
        if (!mismaHora(a.getHoraSalida(), salida)) {
            a.setHoraSalida(salida);
            a.setMetodoSalida(salida != null ? MetodoMarcacion.MANUAL : null);
            a.setConfianzaSalida(null);
        }
        a.setEstado(estado);
        return asistenciaPort.guardar(a);
    }

    /** El formulario manual trabaja con minutos; la marca facial guarda segundos. */
    private static boolean mismaHora(LocalTime a, LocalTime b) {
        if (a == null || b == null) {
            return Objects.equals(a, b);
        }
        return a.truncatedTo(ChronoUnit.MINUTES).equals(b.truncatedTo(ChronoUnit.MINUTES));
    }

    @Override
    public List<Asistencia> registrarLote(UsuarioSesion actor, Integer idObra, LocalDate fecha,
                                          List<FilaAsistencia> filas) {
        PoliticaAcceso.verificar(actor, PoliticaAcceso.Permiso.REGISTRAR_ASISTENCIA);
        if (filas == null || filas.isEmpty() || filas.size() > 200 || filas.stream().anyMatch(java.util.Objects::isNull)) {
            throw new ReglaNegocioException("Incluye entre 1 y 200 trabajadores para registrar asistencia.");
        }
        List<Asistencia> registradas = new ArrayList<>(filas.size());
        for (FilaAsistencia fila : filas) {
            registradas.add(registrar(
                    actor,
                    fila.idEmpleado(),
                    idObra,
                    fecha,
                    fila.horaEntrada(),
                    fila.horaSalida(),
                    fila.estado()
            ));
        }
        return registradas;
    }
}
