package com.sigoc.sigoc_web.support.notificaciones.application;

import com.sigoc.sigoc_web.domain.models.RolSistema;
import com.sigoc.sigoc_web.domain.models.UsuarioSesion;
import com.sigoc.sigoc_web.modules.abastecimiento.api.ConsultaAlertasStockApi;
import com.sigoc.sigoc_web.modules.identidad.api.ConsultaDestinatariosApi;
import com.sigoc.sigoc_web.modules.obras.api.ConsultaObrasActivasApi;
import com.sigoc.sigoc_web.shared.kernel.exceptions.ServicioNoDisponibleException;
import com.sigoc.sigoc_web.support.autorizacion.api.PoliticaAcceso;
import com.sigoc.sigoc_web.support.notificaciones.api.AvisosOperativosUseCase;
import com.sigoc.sigoc_web.support.notificaciones.domain.ports.out.MensajeriaPort;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Set;

/**
 * Stock mínimo (una vez al día por material), obras con el plazo vencido (una vez por
 * fecha de fin planificada) y cobros registrados. Los mensajes no llevan montos ni datos personales.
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
        return mensajeria.disponible() ? emitirVigentes("") : 0;
    }

    @Override
    public int emitirAhora(UsuarioSesion actor) {
        PoliticaAcceso.verificar(actor, PoliticaAcceso.Permiso.ENVIAR_ALERTAS);
        if (!mensajeria.disponible()) {
            throw new ServicioNoDisponibleException("Los avisos por Telegram no están disponibles en este momento.");
        }
        // La clave por minuto permite reenviar a pedido sin duplicar por un doble clic.
        return emitirVigentes(":manual-" + LocalDateTime.now(reloj).format(DateTimeFormatter.ofPattern("yyyyMMddHHmm")));
    }

    @Override
    public int pagoRegistrado(Integer idPago, String nombreObra) {
        if (!mensajeria.disponible()) {
            return 0;
        }
        List<String> interesados = sujetos(Set.of(RolSistema.GERENTE, RolSistema.CONTADOR));
        return interesados.isEmpty() ? 0 : mensajeria.enviar(interesados, "pago:" + idPago,
                recortar("SIGOC: se registró un pago de la obra " + nombreObra + ". Revisa el detalle en Pasarela de Pagos."));
    }

    private int emitirVigentes(String sufijo) {
        LocalDate hoy = LocalDate.now(reloj);
        int total = 0;
        List<String> almacen = sujetos(Set.of(RolSistema.ALMACENERO, RolSistema.GERENTE));
        if (!almacen.isEmpty()) {
            for (var alerta : stock.alertas()) {
                total += mensajeria.enviar(almacen, "stock:" + alerta.idMaterial() + ":" + hoy + sufijo,
                        recortar("SIGOC: stock bajo de " + alerta.nombre() + ": " + alerta.stockActual().toPlainString()
                                + " " + alerta.unidadMedida() + " (mínimo " + alerta.stockMinimo().toPlainString() + ")."));
            }
        }
        List<String> gerencia = sujetos(Set.of(RolSistema.GERENTE));
        if (!gerencia.isEmpty()) {
            for (var obra : obras.listarActivas()) {
                if (obra.operable() && obra.fechaFinPlan() != null && obra.fechaFinPlan().isBefore(hoy)) {
                    total += mensajeria.enviar(gerencia, "obra-plazo:" + obra.idObra() + ":" + obra.fechaFinPlan() + sufijo,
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
