package com.sigoc.sigoc_web.modules.obras.application.usecases;

import com.sigoc.sigoc_web.shared.kernel.exceptions.RecursoNoEncontradoException;
import com.sigoc.sigoc_web.shared.kernel.exceptions.ReglaNegocioException;
import com.sigoc.sigoc_web.support.auditoria.api.AuditoriaEvento;
import com.sigoc.sigoc_web.support.clientes.api.ClienteVista;
import com.sigoc.sigoc_web.modules.obras.domain.models.Obra;
import com.sigoc.sigoc_web.domain.models.UsuarioSesion;
import com.sigoc.sigoc_web.modules.obras.domain.ports.in.GestionarObraUseCase;
import com.sigoc.sigoc_web.support.auditoria.api.AuditoriaEventoPort;
import com.sigoc.sigoc_web.support.clientes.api.ConsultaClientesApi;
import com.sigoc.sigoc_web.modules.obras.domain.ports.out.AdministracionObraPort;
import com.sigoc.sigoc_web.modules.obras.domain.ports.out.PartidaPort;
import com.sigoc.sigoc_web.modules.obras.api.spi.ConsultaDependenciasObra;
import com.sigoc.sigoc_web.support.autorizacion.api.PoliticaAcceso;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

/**
 * CU-03: Gestión del ciclo de vida de obras civiles y cierre formal (solo GERENTE).
 */
public class GestionarObra implements GestionarObraUseCase {

    private static final Set<String> ESTADOS_VALIDOS = Set.of(
            "Planificada", "En Ejecución", "Suspendida", "Finalizada");

    private final AdministracionObraPort obraPort;
    private final ConsultaDependenciasObra dependencias;
    private final ConsultaClientesApi clientePort;
    private final AuditoriaEventoPort auditoriaPort;
    private final Clock clock;
    private final PartidaPort partidaPort;

    public GestionarObra(AdministracionObraPort obraPort, ConsultaClientesApi clientePort, ConsultaDependenciasObra dependencias) {
        this(obraPort, clientePort, dependencias, null, Clock.systemDefaultZone());
    }

    public GestionarObra(AdministracionObraPort obraPort, ConsultaClientesApi clientePort, ConsultaDependenciasObra dependencias,
                         AuditoriaEventoPort auditoriaPort, Clock clock) {
        this(obraPort, clientePort, dependencias, auditoriaPort, clock, null);
    }

    public GestionarObra(AdministracionObraPort obraPort, ConsultaClientesApi clientePort, ConsultaDependenciasObra dependencias,
                         AuditoriaEventoPort auditoriaPort, Clock clock, PartidaPort partidaPort) {
        this.obraPort = obraPort;
        this.dependencias = dependencias;
        this.clientePort = clientePort;
        this.auditoriaPort = auditoriaPort;
        this.clock = clock != null ? clock : Clock.systemDefaultZone();
        this.partidaPort = partidaPort;
    }

    @Override
    public List<Obra> listar(UsuarioSesion actor) {
        PoliticaAcceso.verificar(actor, PoliticaAcceso.Permiso.VER_OBRAS);
        return obraPort.findAllActivas();
    }

    @Override
    public Obra guardar(UsuarioSesion actor, Integer idObra, Integer idCliente,
                        String nombre, String cliente, String ubicacion,
                        BigDecimal presupuestoTotal, LocalDate fechaInicioPlan,
                        LocalDate fechaFinPlan, String estado) {
        PoliticaAcceso.verificar(actor, PoliticaAcceso.Permiso.GESTIONAR_OBRAS);
        if (nombre == null || nombre.isBlank()) {
            throw new ReglaNegocioException("Completa el campo obligatorio: nombre.");
        }

        BigDecimal presupuestoBd = presupuestoTotal == null
                ? null
                : presupuestoTotal.setScale(2, RoundingMode.HALF_UP);
        if (presupuestoBd == null || presupuestoBd.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ReglaNegocioException("El campo presupuesto_total debe ser mayor que cero.");
        }
        if (fechaInicioPlan == null || fechaFinPlan == null) {
            throw new ReglaNegocioException("Las fechas planificadas de inicio y fin son obligatorias.");
        }
        if (fechaFinPlan.isBefore(fechaInicioPlan)) {
            throw new ReglaNegocioException("La fecha de fin no puede ser anterior a la fecha de inicio.");
        }

        Obra obra;
        if (idObra != null) {
            obra = obraPort.findByIdParaActualizar(idObra)
                    .filter(Obra::isActivo)
                    .orElseThrow(() -> new RecursoNoEncontradoException("No se encontró la obra."));
            if (!obra.isOperable()) {
                throw new ReglaNegocioException(
                        "Una obra finalizada no puede modificarse ni reabrirse (RF-03).");
            }
            if (partidaPort != null && partidaPort.findActivasByObra(idObra).stream().anyMatch(p ->
                    p.getFechaInicioPlan() != null && (p.getFechaInicioPlan().isBefore(fechaInicioPlan)
                            || p.getFechaFinPlan().isAfter(fechaFinPlan)))) {
                throw new ReglaNegocioException("El nuevo período dejaría partidas fuera de la obra. Reprograma primero esas partidas.");
            }
        } else {
            obra = new Obra();
            obra.setActivo(true);
        }

        Integer idClienteFinal = idCliente;
        String nombreClienteRegistrado = cliente == null ? "" : cliente.trim();
        if (idCliente != null && idCliente > 0) {
            if (clientePort != null) {
                ClienteVista cli = clientePort.findById(idCliente)
                        .filter(ClienteVista::isActivo)
                        .orElseThrow(() -> new ReglaNegocioException(
                                "El cliente seleccionado no existe o se encuentra inactivo."));
                nombreClienteRegistrado = cli.getNombreRazonSocial();
            }
        } else {
            idClienteFinal = null;
        }

        if (nombreClienteRegistrado.isBlank()) {
            throw new ReglaNegocioException("Completa el campo obligatorio: cliente.");
        }

        if (estado != null && !estado.isBlank()) {
            String estadoLimpio = estado.trim();
            if (!ESTADOS_VALIDOS.contains(estadoLimpio)) {
                throw new ReglaNegocioException("Estado de obra no válido.");
            }
            obra.setEstado(estadoLimpio);
        } else if (obra.getEstado() == null || obra.getEstado().isBlank()) {
            obra.setEstado("Planificada");
        }

        obra.setIdCliente(idClienteFinal);
        obra.setNombre(nombre.trim());
        // Solo guardar la obra refresca el nombre registrado desde el cliente vinculado.
        obra.setCliente(nombreClienteRegistrado);
        obra.setUbicacion(ubicacion == null || ubicacion.isBlank() ? null : ubicacion.trim());
        obra.setPresupuestoTotal(presupuestoBd);
        obra.setFechaInicioPlan(fechaInicioPlan);
        obra.setFechaFinPlan(fechaFinPlan);
        return obraPort.guardar(obra);
    }

    @Override
    public void eliminar(UsuarioSesion actor, Integer idObra) {
        PoliticaAcceso.verificar(actor, PoliticaAcceso.Permiso.GESTIONAR_OBRAS);
        if (idObra == null || idObra <= 0) {
            throw new ReglaNegocioException("Selecciona una obra válida.");
        }
        obraPort.findByIdParaActualizar(idObra)
                .filter(Obra::isActivo)
                .orElseThrow(() -> new RecursoNoEncontradoException("No se encontró la obra."));
        if (dependencias.tieneMovimientos(idObra)) {
            throw new ReglaNegocioException(
                    "No se puede eliminar una obra que tiene partidas o movimientos registrados (RF-03). Utilice la opción de cerrar/finalizar obra.");
        }
        obraPort.desactivar(idObra);
    }

    @Override
    public void cerrar(UsuarioSesion actor, Integer idObra) {
        PoliticaAcceso.verificar(actor, PoliticaAcceso.Permiso.GESTIONAR_OBRAS);
        if (idObra == null || idObra <= 0) {
            throw new ReglaNegocioException("Selecciona una obra válida.");
        }
        Obra obra = obraPort.findByIdParaActualizar(idObra)
                .filter(Obra::isActivo)
                .orElseThrow(() -> new RecursoNoEncontradoException("No se encontró la obra."));
        obraPort.cerrar(idObra);
        if (auditoriaPort != null) {
            auditoriaPort.registrar(AuditoriaEvento.crear(
                    clock, actor, "CIERRE_OBRA", "obra", String.valueOf(idObra),
                    "EXITO", "Cierre formal de obra: " + obra.getNombre()));
        }
    }
}
