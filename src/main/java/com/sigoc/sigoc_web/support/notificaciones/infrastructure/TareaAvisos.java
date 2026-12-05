package com.sigoc.sigoc_web.support.notificaciones.infrastructure;

import com.sigoc.sigoc_web.support.notificaciones.api.AvisosOperativosUseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Revisión periódica. Sin ms-notificaciones configurado no hace nada. */
@Component
public class TareaAvisos {

    private static final Logger LOG = LoggerFactory.getLogger(TareaAvisos.class);

    private final AvisosOperativosUseCase avisos;

    public TareaAvisos(AvisosOperativosUseCase avisos) {
        this.avisos = avisos;
    }

    @Scheduled(initialDelayString = "PT1M", fixedDelayString = "${sigoc.notificaciones.intervalo:PT15M}")
    public void revisar() {
        try {
            int encolados = avisos.emitir();
            if (encolados > 0) {
                LOG.info("Avisos encolados: {}", encolados);
            }
        } catch (RuntimeException e) {
            LOG.warn("No se pudieron emitir los avisos: {}", e.getClass().getSimpleName());
        }
    }
}
