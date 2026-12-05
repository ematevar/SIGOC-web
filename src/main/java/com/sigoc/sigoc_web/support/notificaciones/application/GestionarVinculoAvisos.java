package com.sigoc.sigoc_web.support.notificaciones.application;

import com.sigoc.sigoc_web.domain.models.UsuarioSesion;
import com.sigoc.sigoc_web.support.notificaciones.api.VinculoAvisosUseCase;
import com.sigoc.sigoc_web.support.notificaciones.domain.ports.out.MensajeriaPort;

import java.util.List;
import java.util.UUID;

public final class GestionarVinculoAvisos implements VinculoAvisosUseCase {

    private final MensajeriaPort mensajeria;

    public GestionarVinculoAvisos(MensajeriaPort mensajeria) {
        this.mensajeria = mensajeria;
    }

    static String sujeto(Integer idUsuario) {
        return "usuario:" + idUsuario;
    }

    @Override
    public Estado estado(UsuarioSesion actor) {
        boolean disponible = mensajeria.disponible();
        return new Estado(disponible, disponible && mensajeria.vinculado(sujeto(actor.idUsuario())));
    }

    @Override
    public Enlace vincular(UsuarioSesion actor) {
        MensajeriaPort.Enlace enlace = mensajeria.crearEnlace(sujeto(actor.idUsuario()));
        return new Enlace(enlace.url(), enlace.expiraEn());
    }

    @Override
    public void desvincular(UsuarioSesion actor) {
        mensajeria.eliminarVinculo(sujeto(actor.idUsuario()));
    }

    @Override
    public boolean enviarPrueba(UsuarioSesion actor) {
        return mensajeria.enviar(List.of(sujeto(actor.idUsuario())), "prueba:" + UUID.randomUUID(),
                "SIGOC: los avisos de tu cuenta están activos.") == 1;
    }
}
