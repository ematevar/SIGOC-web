package com.sigoc.notificaciones.application.service;

import com.sigoc.notificaciones.application.port.MensajeriaPort;
import com.sigoc.notificaciones.application.port.RepositorioPort;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.util.List;

/** Cola de avisos: no repite una clave por destinatario y reintenta con espera creciente. */
@Service
public class EnvioService {

    static final int INTENTOS_MAXIMOS = 5;

    private final RepositorioPort repositorio;
    private final MensajeriaPort mensajeria;
    private final Clock reloj;

    public EnvioService(RepositorioPort repositorio, MensajeriaPort mensajeria, Clock reloj) {
        this.repositorio = repositorio;
        this.mensajeria = mensajeria;
        this.reloj = reloj;
    }

    /** Quien aún no vinculó su chat se omite sin registrar la clave: lo recibirá más adelante. */
    public int encolar(List<String> destinatarios, String clave, String texto) {
        int encolados = 0;
        for (String sujeto : destinatarios.stream().distinct().toList()) {
            if (repositorio.chatDe(sujeto).isPresent() && repositorio.encolar(sujeto, clave, texto, reloj.instant())) {
                encolados++;
            }
        }
        return encolados;
    }

    public void despachar() {
        if (!mensajeria.configurada()) {
            return;
        }
        for (RepositorioPort.Envio envio : repositorio.pendientes(reloj.instant(), 20)) {
            if (envio.intentos() >= INTENTOS_MAXIMOS) {
                repositorio.marcar(envio.id(), "FALLIDO", envio.intentos(), reloj.instant());
                continue;
            }
            var chat = repositorio.chatDe(envio.sujeto());
            if (chat.isEmpty()) {
                repositorio.marcar(envio.id(), "DESCARTADO", envio.intentos(), reloj.instant());
                continue;
            }
            // No se mantiene una transacción abierta durante HTTP. Una caída conserva el contador.
            if (!repositorio.reservarIntento(envio.id(), envio.intentos(), reloj.instant(),
                    reloj.instant().plus(Duration.ofMinutes(2)))) continue;
            MensajeriaPort.Resultado resultado = mensajeria.enviar(chat.get(), envio.texto());
            int intentos = envio.intentos() + 1;
            switch (resultado.estado()) {
                case ENVIADO -> repositorio.marcar(envio.id(), "ENVIADO", intentos, reloj.instant());
                case BLOQUEADO -> {
                    repositorio.marcar(envio.id(), "DESCARTADO", intentos, reloj.instant());
                    repositorio.eliminarChat(chat.get());
                }
                case REINTENTAR -> {
                    Duration espera = Duration.ofSeconds(30L << Math.min(intentos, 6));
                    if (resultado.esperar().compareTo(espera) > 0) {
                        espera = resultado.esperar();
                    }
                    repositorio.marcar(envio.id(), intentos >= INTENTOS_MAXIMOS ? "FALLIDO" : "PENDIENTE",
                            intentos, reloj.instant().plus(espera));
                }
            }
        }
    }
}
