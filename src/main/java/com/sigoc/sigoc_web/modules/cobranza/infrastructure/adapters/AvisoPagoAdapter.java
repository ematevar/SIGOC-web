package com.sigoc.sigoc_web.modules.cobranza.infrastructure.adapters;

import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.AvisoPagoPort;
import com.sigoc.sigoc_web.support.notificaciones.api.AvisosOperativosUseCase;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/** Envía el aviso solo si la transacción del pago se confirma, y fuera del hilo que cobra. */
@Component
public class AvisoPagoAdapter implements AvisoPagoPort {

    private static final Logger LOG = LoggerFactory.getLogger(AvisoPagoAdapter.class);

    private final AvisosOperativosUseCase avisos;
    // Cola acotada: si el servicio de avisos está caído, los excedentes se descartan.
    private final ExecutorService envios = new ThreadPoolExecutor(1, 1, 0, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(100), new ThreadPoolExecutor.DiscardPolicy());

    public AvisoPagoAdapter(AvisosOperativosUseCase avisos) {
        this.avisos = avisos;
    }

    @Override
    public void pagoRegistrado(Integer idPago, String nombreObra) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            encolar(idPago, nombreObra);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                encolar(idPago, nombreObra);
            }
        });
    }

    private void encolar(Integer idPago, String nombreObra) {
        envios.execute(() -> {
            try {
                avisos.pagoRegistrado(idPago, nombreObra);
            } catch (RuntimeException e) {
                LOG.warn("No se pudo avisar el pago {}: {}", idPago, e.getClass().getSimpleName());
            }
        });
    }

    @PreDestroy
    public void cerrar() {
        envios.shutdownNow();
    }
}
