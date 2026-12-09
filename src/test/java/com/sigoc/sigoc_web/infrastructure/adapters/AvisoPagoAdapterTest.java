package com.sigoc.sigoc_web.infrastructure.adapters;

import com.sigoc.sigoc_web.modules.cobranza.infrastructure.adapters.AvisoPagoAdapter;
import com.sigoc.sigoc_web.support.notificaciones.api.AvisosOperativosUseCase;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import static org.mockito.Mockito.*;

class AvisoPagoAdapterTest {

    private final AvisosOperativosUseCase avisos = mock(AvisosOperativosUseCase.class);
    private final AvisoPagoAdapter adaptador = new AvisoPagoAdapter(avisos);

    @AfterEach
    void cerrar() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
        adaptador.cerrar();
    }

    @Test
    void avisaSoloDespuesDeConfirmarLaTransaccion() {
        TransactionSynchronizationManager.initSynchronization();

        adaptador.pagoRegistrado(31, "Puente");
        verify(avisos, after(200).never()).pagoRegistrado(31, "Puente");

        TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
        verify(avisos, timeout(2000)).pagoRegistrado(31, "Puente");
    }

    @Test
    void unFalloDelAvisoNoLlegaAQuienRegistraElPago() {
        when(avisos.pagoRegistrado(31, "Puente")).thenThrow(new IllegalStateException("caído"));

        adaptador.pagoRegistrado(31, "Puente");

        verify(avisos, timeout(2000)).pagoRegistrado(31, "Puente");
    }
}
