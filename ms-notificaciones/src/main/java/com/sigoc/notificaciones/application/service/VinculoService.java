package com.sigoc.notificaciones.application.service;

import com.sigoc.notificaciones.application.port.MensajeriaPort;
import com.sigoc.notificaciones.application.port.BandejaTelegramPort.Comando;
import com.sigoc.notificaciones.application.port.BandejaTelegramPort.Mensaje;
import com.sigoc.notificaciones.application.port.RepositorioPort;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

/**
 * Vincula una cuenta de SIGOC con un chat. El enlace es de un solo uso, vence en diez
 * minutos y solo se guarda el hash de su token.
 */
@Service
public class VinculoService {

    static final Duration VIGENCIA = Duration.ofMinutes(10);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final RepositorioPort repositorio;
    private final MensajeriaPort mensajeria;
    private final Clock reloj;

    public VinculoService(RepositorioPort repositorio, MensajeriaPort mensajeria, Clock reloj) {
        this.repositorio = repositorio;
        this.mensajeria = mensajeria;
        this.reloj = reloj;
    }

    public record Enlace(String url, Instant expiraEn) {
    }

    public Enlace crearEnlace(String sujeto) {
        String bot = mensajeria.nombreBot();
        byte[] bytes = new byte[24];
        RANDOM.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        Instant expira = reloj.instant().plus(VIGENCIA);
        repositorio.guardarToken(sujeto, hash(token), expira);
        return new Enlace("https://t.me/" + bot + "?start=" + token, expira);
    }

    public boolean vinculado(String sujeto) {
        return repositorio.chatDe(sujeto).isPresent();
    }

    public void eliminar(String sujeto) {
        repositorio.eliminarVinculo(sujeto);
    }

    /** Solo atiende chats privados: en un grupo, los avisos quedarían a la vista de terceros. */
    public static Mensaje preparar(MensajeriaPort.Actualizacion actualizacion) {
        if (!actualizacion.privado() || actualizacion.texto() == null) {
            return new Mensaje(actualizacion.id(), actualizacion.chatId(), Comando.IGNORAR, null);
        }
        String texto = actualizacion.texto().strip();
        if (texto.startsWith("/start ")) {
            return new Mensaje(actualizacion.id(), actualizacion.chatId(), Comando.VINCULAR,
                    hash(texto.substring(7).strip()));
        }
        return new Mensaje(actualizacion.id(), actualizacion.chatId(),
                texto.equals("/stop") ? Comando.DESVINCULAR : Comando.AYUDA, null);
    }

    /** Solo se invoca dentro de la transacción de ProcesarTelegramService. */
    String aplicar(Mensaje mensaje) {
        return switch (mensaje.comando()) {
            case IGNORAR -> null;
            case AYUDA -> "Para vincular tu cuenta, usa el enlace que genera SIGOC.";
            case VINCULAR -> repositorio.consumirToken(mensaje.tokenHash(), mensaje.chatId(), reloj.instant()).isPresent()
                    ? "Cuenta de SIGOC vinculada. Envía /stop para dejar de recibir avisos."
                    : "El enlace no es válido o venció. Genera uno nuevo desde SIGOC.";
            case DESVINCULAR -> {
                repositorio.eliminarChat(mensaje.chatId());
                yield "Ya no recibirás avisos de SIGOC en este chat.";
            }
        };
    }

    private static String hash(String token) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
