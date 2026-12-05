package com.sigoc.notificaciones.application.port;

import java.time.Duration;
import java.util.List;

/** Canal de mensajería. Hoy es Telegram; el resto del servicio no lo sabe. */
public interface MensajeriaPort {

    boolean configurada();

    /** Nombre de usuario del bot, para armar el enlace de vinculación. */
    String nombreBot();

    List<Actualizacion> recibir(long desde);

    Resultado enviar(long chatId, String texto);

    record Actualizacion(long id, long chatId, boolean privado, String texto) {
    }

    record Resultado(Estado estado, Duration esperar) {
        public static final Resultado ENVIADO = new Resultado(Estado.ENVIADO, Duration.ZERO);
        public static final Resultado BLOQUEADO = new Resultado(Estado.BLOQUEADO, Duration.ZERO);

        public static Resultado reintentar(Duration esperar) {
            return new Resultado(Estado.REINTENTAR, esperar);
        }
    }

    enum Estado { ENVIADO, BLOQUEADO, REINTENTAR }
}
