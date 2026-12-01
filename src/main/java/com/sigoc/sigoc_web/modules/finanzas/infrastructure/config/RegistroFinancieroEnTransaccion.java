package com.sigoc.sigoc_web.modules.finanzas.infrastructure.config;
import com.sigoc.sigoc_web.modules.finanzas.api.RegistroFinancieroPorOrigen;
import org.springframework.transaction.support.TransactionSynchronizationManager;
/** No abre ni confirma TX: exige la transaccion de escritura del origen. */
public final class RegistroFinancieroEnTransaccion implements RegistroFinancieroPorOrigen {
    private final RegistroFinancieroPorOrigen registro;
    public RegistroFinancieroEnTransaccion(RegistroFinancieroPorOrigen registro){this.registro=registro;}
    private void exigirTransaccion(){
        if(!TransactionSynchronizationManager.isActualTransactionActive() || TransactionSynchronizationManager.isCurrentTransactionReadOnly())
            throw new IllegalStateException("El registro financiero por origen requiere una transaccion de escritura activa.");
    }
    public Integer registrarCompra(Compra c){exigirTransaccion();return registro.registrarCompra(c);}
    public Integer registrarPlanilla(Planilla c){exigirTransaccion();return registro.registrarPlanilla(c);}
    public Integer registrarPagoAprobado(PagoAprobado c){exigirTransaccion();return registro.registrarPagoAprobado(c);}
}
