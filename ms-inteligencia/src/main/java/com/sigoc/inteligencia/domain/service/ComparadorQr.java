package com.sigoc.inteligencia.domain.service;

import com.sigoc.inteligencia.domain.model.DatosQrSunat;
import com.sigoc.inteligencia.domain.model.FacturaLeida;
import com.sigoc.inteligencia.domain.model.VerificacionQr;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Compara los datos clave que leyó la IA con el QR del comprobante. El QR es exacto porque lo
 * genera el sistema del emisor. No corrige nada: si algo difiere, agrega una advertencia
 * para que la persona revise la foto antes de confirmar.
 */
public final class ComparadorQr {

    private static final BigDecimal TOLERANCIA = new BigDecimal("0.01");
    private static final Pattern SERIE_NUMERO = Pattern.compile("^([A-Z0-9]{4})-(\\d{1,8})$");

    public FacturaLeida comparar(FacturaLeida f, DatosQrSunat qr) {
        List<String> dif = new ArrayList<>();
        texto("RUC", f.rucEmisor(), qr.rucEmisor(), dif);
        if (!mismaSerieNumero(f.serieNumero(), qr)) {
            dif.add(f.serieNumero() == null
                    ? "La IA no leyó la serie y número; según el QR es " + qr.serieNumero() + "."
                    : "El QR dice " + qr.serieNumero() + ", pero la IA leyó " + f.serieNumero() + ". Revisa la foto.");
        }
        if (qr.tipoComprobante() != null && f.tipoComprobante() != null
                && !qr.tipoComprobante().equals(f.tipoComprobante())) {
            dif.add("El QR dice que es " + qr.tipoComprobante() + ", pero la IA leyó " + f.tipoComprobante() + ".");
        }
        if (qr.fechaEmision() != null) {
            texto("fecha de emisión", str(f.fechaEmision()), qr.fechaEmision().toString(), dif);
        }
        monto("IGV", f.igv(), qr.igv(), dif);
        monto("total", f.total(), qr.total(), dif);

        List<String> advertencias = new ArrayList<>(f.advertencias());
        advertencias.addAll(dif);
        return f.conVerificacionQr(dif.isEmpty() ? VerificacionQr.COINCIDE : VerificacionQr.NO_COINCIDE, advertencias);
    }

    private static void texto(String campo, String ia, String qr, List<String> dif) {
        if (ia == null) {
            dif.add("La IA no leyó " + articulo(campo) + "; según el QR es " + qr + ".");
        } else if (!ia.equals(qr)) {
            dif.add("El QR dice " + campo + " " + qr + ", pero la IA leyó " + ia + ". Revisa la foto.");
        }
    }

    private static void monto(String campo, BigDecimal ia, BigDecimal qr, List<String> dif) {
        if (qr == null) {
            return;
        }
        if (ia == null) {
            dif.add("La IA no leyó " + articulo(campo) + "; según el QR es " + plata(qr) + ".");
        } else if (ia.subtract(qr).abs().compareTo(TOLERANCIA) > 0) {
            dif.add("El QR dice " + campo + " " + plata(qr) + ", pero la IA leyó " + plata(ia) + ". Revisa la foto.");
        }
    }

    private static boolean mismaSerieNumero(String leida, DatosQrSunat qr) {
        if (leida == null) {
            return false;
        }
        Matcher m = SERIE_NUMERO.matcher(leida);
        return m.matches() && m.group(1).equals(qr.serie()) && Long.parseLong(m.group(2)) == qr.numero();
    }

    private static String articulo(String campo) {
        return (campo.startsWith("fecha") ? "la " : "el ") + campo;
    }

    private static String plata(BigDecimal valor) {
        return valor.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private static String str(Object o) {
        return Objects.toString(o, null);
    }
}
