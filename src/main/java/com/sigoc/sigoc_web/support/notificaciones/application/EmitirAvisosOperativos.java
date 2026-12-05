package com.sigoc.sigoc_web.support.notificaciones.application;

import com.sigoc.sigoc_web.domain.models.RolSistema;
import com.sigoc.sigoc_web.modules.abastecimiento.api.ConsultaAlertasStockApi;
import com.sigoc.sigoc_web.modules.identidad.api.ConsultaDestinatariosApi;
import com.sigoc.sigoc_web.modules.obras.api.ConsultaObrasActivasApi;
import com.sigoc.sigoc_web.support.notificaciones.api.AvisosOperativosUseCase;
import com.sigoc.sigoc_web.support.notificaciones.domain.ports.out.MensajeriaPort;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

/**
 * Stock mínimo (una vez al día por material) y obras con el plazo vencido (una vez por
 * fecha de fin planificada). Los mensajes no llevan montos ni datos personales.
 */
public final class EmitirAvisosOperativos implements AvisosOperativosUseCase {

    private final MensajeriaPort mensajeria;
    private final ConsultaDestinatariosApi destinatarios;
    private final ConsultaAlertasStockApi stock;
    private final ConsultaObrasActivasApi obras;
    private final Clock reloj;

    public EmitirAvisosOperativos(MensajeriaPort mensajeria, ConsultaDestinatariosApi destinatarios,
                                  ConsultaAlertasStockApi stock, ConsultaObrasActivasApi obras, Clock reloj) {
        this.mensajeria = mensajeria;
        this.destinatarios = destinatarios;
        this.stock = stock;
        this.obras = obras;
        this.reloj = reloj;
    }

    @Override
    public int emitir() {
        if (!mensajeria.disponible()) {
            return 0;
        }
        LocalDate hoy = LocalDate.now(reloj);
        int total = 0;
        List<String> almacen = sujetos(Set.of(RolSistema.ALMACENERO, RolSistema.GERENTE));
        if (!almacen.isEmpty()) {
            for (var alerta : stock.alertas()) {
                total += mensajeria.enviar(almacen, "stock:" + alerta.idMaterial() + ":" + hoy,
                        recortar("SIGOC: stock bajo de " + alerta.nombre() + ": " + alerta.stockActual().toPlainString()
                                + " " + alerta.unidadMedida() + " (mínimo " + alerta.stockMinimo().toPlainString() + ")."));
            }
        }
        List<String> gerencia = sujetos(Set.of(RolSistema.GERENTE));
        if (!gerencia.isEmpty()) {
            for (var obra : obras.listarActivas()) {
                if (obra.operable() && obra.fechaFinPlan() != null && obra.fechaFinPlan().isBefore(hoy)) {
                    total += mensajeria.enviar(gerencia, "obra-plazo:" + obra.idObra() + ":" + obra.fechaFinPlan(),
                            recortar("SIGOC: la obra " + obra.nombre() + " superó su fecha de fin planificada ("
                                    + obra.fechaFinPlan() + ")."));
                }
            }
        }
        return total;
    }

    private List<String> sujetos(Set<RolSistema> roles) {
        return destinatarios.idsActivos(roles).stream().map(GestionarVinculoAvisos::sujeto).toList();
    }

    private static String recortar(String texto) {
        return texto.length() <= 1000 ? texto : texto.substring(0, 1000);
    }
}
