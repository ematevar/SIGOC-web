package com.sigoc.sigoc_web.modules.personal.domain.models;

/**
 * Rostro detectado en un fotograma sin espejar. "Derecho" e "izquierdo" son los del trabajador,
 * por lo que el ojo derecho aparece a la izquierda de la imagen (convención de YuNet).
 */
public record DeteccionRostro(PuntoFacial ojoDerecho, PuntoFacial ojoIzquierdo, PuntoFacial nariz,
                              PuntoFacial bocaDerecha, PuntoFacial bocaIzquierda,
                              double puntaje, EmbeddingFacial embedding) {

    /** Giro horizontal: positivo cuando el trabajador gira hacia su izquierda. */
    public double yaw() {
        double distanciaOjos = Math.hypot(ojoIzquierdo.x() - ojoDerecho.x(), ojoIzquierdo.y() - ojoDerecho.y());
        return distanciaOjos == 0 ? 0 : (nariz.x() - (ojoDerecho.x() + ojoIzquierdo.x()) / 2) / distanciaOjos;
    }

    /** Posición vertical de la nariz entre ojos y boca; disminuye al levantar el mentón. */
    public double pitch() {
        double yOjos = (ojoDerecho.y() + ojoIzquierdo.y()) / 2;
        double yBoca = (bocaDerecha.y() + bocaIzquierda.y()) / 2;
        return yBoca == yOjos ? 0 : (nariz.y() - yOjos) / (yBoca - yOjos);
    }

    public boolean mismosPuntos(DeteccionRostro otra) {
        return ojoDerecho.equals(otra.ojoDerecho) && ojoIzquierdo.equals(otra.ojoIzquierdo)
                && nariz.equals(otra.nariz) && bocaDerecha.equals(otra.bocaDerecha)
                && bocaIzquierda.equals(otra.bocaIzquierda);
    }
}
