package com.sigoc.sigoc_web.modules.personal.domain.models;

/** {@code asistencia} es null cuando no se marcó (coincidencia dudosa o rechazada). */
public record ResultadoMarcacionFacial(Asistencia asistencia, Empleado empleado, double similitud,
                                       ClasificacionCoincidencia clasificacion) {
}
