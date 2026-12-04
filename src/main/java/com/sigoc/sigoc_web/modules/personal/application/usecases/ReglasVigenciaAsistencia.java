package com.sigoc.sigoc_web.modules.personal.application.usecases;

import com.sigoc.sigoc_web.modules.obras.api.ObraVista;
import com.sigoc.sigoc_web.modules.personal.domain.models.Empleado;
import com.sigoc.sigoc_web.shared.kernel.exceptions.ReglaNegocioException;
import java.time.LocalDate;

/** Vigencia común al registro manual y facial, evaluada bajo el bloqueo de obra. */
final class ReglasVigenciaAsistencia {
    private ReglasVigenciaAsistencia() {}
    static void verificar(Empleado empleado, ObraVista obra, LocalDate fecha) {
        if ((empleado.getFechaIngreso() != null && fecha.isBefore(empleado.getFechaIngreso()))
                || (obra.getFechaInicioPlan() != null && fecha.isBefore(obra.getFechaInicioPlan()))
                || (obra.getFechaFinPlan() != null && fecha.isAfter(obra.getFechaFinPlan()))) {
            throw new ReglaNegocioException("La asistencia debe estar dentro de la vigencia laboral y del cronograma de obra.");
        }
    }
}
