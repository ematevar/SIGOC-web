package com.sigoc.sigoc_web.modules.finanzas.application.usecases;

import com.sigoc.sigoc_web.shared.kernel.exceptions.ReglaNegocioException;
import com.sigoc.sigoc_web.modules.finanzas.domain.models.Ingreso;
import com.sigoc.sigoc_web.modules.obras.api.ObraVista;
import com.sigoc.sigoc_web.domain.models.UsuarioSesion;
import com.sigoc.sigoc_web.modules.finanzas.domain.ports.in.GestionarIngresoUseCase;
import com.sigoc.sigoc_web.modules.finanzas.domain.ports.out.IngresoPort;
import com.sigoc.sigoc_web.modules.obras.api.ConsultaObrasApi;
import com.sigoc.sigoc_web.support.autorizacion.api.PoliticaAcceso;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

/**
 * CU-13: Registro y consulta de ingresos financieros dentro del cronograma de una obra activa.
 */
public class GestionarIngreso implements GestionarIngresoUseCase {

    private final IngresoPort ingresoPort;
    private final ConsultaObrasApi obraPort;
    private final Clock clock;

    public GestionarIngreso(IngresoPort ingresoPort, ConsultaObrasApi obraPort, Clock clock) {
        this.ingresoPort = ingresoPort;
        this.obraPort = obraPort;
        this.clock = clock;
    }

    @Override
    public List<Ingreso> listar(UsuarioSesion actor, Integer idObra) {
        PoliticaAcceso.verificar(actor, PoliticaAcceso.Permiso.VER_INGRESOS);
        return idObra != null ? ingresoPort.findActivosByObra(idObra) : ingresoPort.findAllActivos();
    }

    @Override
    public Ingreso registrar(UsuarioSesion actor, Integer idObra, LocalDate fecha,
                             String concepto, BigDecimal monto) {
        PoliticaAcceso.verificar(actor, PoliticaAcceso.Permiso.GESTIONAR_INGRESOS);
        BigDecimal montoBd = monto == null ? null : monto.setScale(2, RoundingMode.HALF_UP);
        if (idObra == null || idObra <= 0 || fecha == null || fecha.isAfter(LocalDate.now(clock))
                || concepto == null || concepto.isBlank()
                || montoBd == null || montoBd.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ReglaNegocioException("Verifica obra, fecha, concepto y monto válido.");
        }

        ObraVista obra = obraPort.findById(idObra).orElse(null);
        if (obra == null || !obra.isOperable()) {
            throw new ReglaNegocioException("La obra no existe o está cerrada (RF-13).");
        }
        if ((obra.getFechaInicioPlan() != null && fecha.isBefore(obra.getFechaInicioPlan()))
                || (obra.getFechaFinPlan() != null && fecha.isAfter(obra.getFechaFinPlan()))) {
            throw new ReglaNegocioException(
                    "La fecha del ingreso debe estar dentro del rango planificado de la obra (RF-13).");
        }

        String conceptoLimpio = concepto.trim();
        if (conceptoLimpio.length() > 150) {
            conceptoLimpio = conceptoLimpio.substring(0, 150);
        }

        Ingreso ingreso = new Ingreso();
        ingreso.setIdObra(idObra);
        ingreso.setFecha(fecha);
        ingreso.setConcepto(conceptoLimpio);
        ingreso.setMonto(montoBd);
        ingreso.setActivo(true);
        return ingresoPort.guardar(ingreso);
    }
}
