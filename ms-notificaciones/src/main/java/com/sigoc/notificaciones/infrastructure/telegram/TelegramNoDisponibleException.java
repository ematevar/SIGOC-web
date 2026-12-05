package com.sigoc.notificaciones.infrastructure.telegram;

/** Sin causa a propósito: la excepción original contiene la URL con el token. */
public class TelegramNoDisponibleException extends RuntimeException {
    public TelegramNoDisponibleException() {
        super("Telegram no está disponible o no está configurado.");
    }
}
