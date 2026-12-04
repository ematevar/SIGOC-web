package com.sigoc.sigoc_web.modules.personal.domain.models;

import java.time.LocalDateTime;

/** Plantilla biométrica activa de un trabajador. No conserva imágenes. */
public record PlantillaFacial(Integer idPlantilla, Integer idEmpleado, EmbeddingFacial embedding, String modelo,
                              double calidad, LocalDateTime fechaConsentimiento, boolean activo) {
}
