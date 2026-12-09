package com.sigoc.sigoc_web.support.notificaciones.api;

import com.sigoc.sigoc_web.domain.models.UsuarioSesion;

/** Avisos operativos por Telegram. Cada método devuelve cuántos mensajes se encolaron. */
public interface AvisosOperativosUseCase {

    /** Revisión periódica: no repite un aviso ya enviado. */
    int emitir();

    /** Envío a pedido de gerencia: repite las alertas vigentes, como máximo una vez por minuto. */
    int emitirAhora(UsuarioSesion actor);

    /** Aviso de un cobro ya registrado, para gerencia y contabilidad. */
    int pagoRegistrado(Integer idPago, String nombreObra);
}
