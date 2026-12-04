package com.sigoc.sigoc_web.modules.personal.domain.models;

/** {@code asistencia} es null cuando no se marcó (coincidencia rechazada, o dudosa sin confirmar). */
public record ResultadoMarcacionFacial(Asistencia asistencia, Empleado empleado, double similitud,
                                       ClasificacionCoincidencia clasificacion) {
}
