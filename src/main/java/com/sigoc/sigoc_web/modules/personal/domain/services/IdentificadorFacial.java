package com.sigoc.sigoc_web.modules.personal.domain.services;

import com.sigoc.sigoc_web.modules.personal.domain.models.ClasificacionCoincidencia;
import com.sigoc.sigoc_web.modules.personal.domain.models.Coincidencia;
import com.sigoc.sigoc_web.modules.personal.domain.models.EmbeddingFacial;
import com.sigoc.sigoc_web.modules.personal.domain.models.PlantillaFacial;
import com.sigoc.sigoc_web.modules.personal.domain.models.UmbralesBiometricos;

import java.util.Collection;
import java.util.Optional;

/** Comparación 1:N (identificar) y 1:1 (verificar) contra plantillas activas. */
public class IdentificadorFacial {

    private final UmbralesBiometricos umbrales;

    public IdentificadorFacial(UmbralesBiometricos umbrales) {
        this.umbrales = umbrales;
    }

    /** Devuelve el mejor candidato; vacío si no hay plantillas activas. */
    public Optional<Coincidencia> identificar(EmbeddingFacial sonda, Collection<PlantillaFacial> plantillas) {
        PlantillaFacial mejor = null;
        double primera = -2;
        double segunda = -2;
        for (PlantillaFacial plantilla : plantillas) {
            if (!plantilla.activo()) {
                continue;
            }
            double similitud = sonda.similitudCoseno(plantilla.embedding());
            if (similitud > primera) {
                if (mejor != null && !mejor.idEmpleado().equals(plantilla.idEmpleado())) {
                    segunda = primera;
                }
                primera = similitud;
                mejor = plantilla;
            } else if (similitud > segunda && !mejor.idEmpleado().equals(plantilla.idEmpleado())) {
                segunda = similitud;
            }
        }
        if (mejor == null) {
            return Optional.empty();
        }
        ClasificacionCoincidencia clasificacion = umbrales.clasificar(primera);
        if (clasificacion == ClasificacionCoincidencia.ACEPTADO && primera - segunda < umbrales.margen()) {
            clasificacion = ClasificacionCoincidencia.DUDOSO;
        }
        return Optional.of(new Coincidencia(mejor.idEmpleado(), primera, clasificacion));
    }

    public Optional<Coincidencia> verificar(EmbeddingFacial sonda, Integer idEmpleado,
                                            Collection<PlantillaFacial> plantillas) {
        return plantillas.stream()
                .filter(p -> p.activo() && p.idEmpleado().equals(idEmpleado))
                .mapToDouble(p -> sonda.similitudCoseno(p.embedding()))
                .boxed()
                .max(Double::compare)
                .map(s -> new Coincidencia(idEmpleado, s, umbrales.clasificar(s)));
    }
}
