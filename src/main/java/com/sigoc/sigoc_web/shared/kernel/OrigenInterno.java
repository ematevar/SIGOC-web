package com.sigoc.sigoc_web.shared.kernel;

import java.net.URI;

/** Una clave interna no puede viajar sin cifrar fuera de la máquina o de la red de contenedores. */
public final class OrigenInterno {

    private OrigenInterno() {
    }

    public static void validar(String base, String variable) {
        URI uri = URI.create(base);
        String host = uri.getHost();
        boolean local = host != null && (host.equals("localhost") || host.equals("127.0.0.1") || !host.contains("."));
        if (host == null || uri.getUserInfo() != null
                || !("https".equals(uri.getScheme()) || ("http".equals(uri.getScheme()) && local))) {
            throw new IllegalArgumentException(
                    variable + " debe usar HTTPS, salvo en localhost o en la red interna de contenedores.");
        }
    }
}
