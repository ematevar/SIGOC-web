package com.sigoc.inteligencia.domain.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Datos del QR de un comprobante electrónico peruano. SUNAT define el texto así, separado por "|":
 * RUC | TIPO | SERIE | NÚMERO | IGV | TOTAL | FECHA | (datos del cliente y resumen, que no se usan).
 * El QR no trae los materiales ni los precios: eso solo lo lee la IA.
 */
public record DatosQrSunat(
        String rucEmisor,
        String tipoComprobante,
        String serie,
        long numero,
        BigDecimal igv,
        BigDecimal total,
        LocalDate fechaEmision
) {
    private static final Pattern RUC = Pattern.compile("\\d{11}");
    private static final Pattern PATRON_SERIE = Pattern.compile("[A-Z0-9]{4}");
    private static final Pattern PATRON_NUMERO = Pattern.compile("\\d{1,8}");
    private static final DateTimeFormatter FECHA_PERU = DateTimeFormatter.ofPattern("dd/MM/uuuu");
    private static final int LARGO_MAXIMO = 1000;

    /** Interpreta el texto de un QR. Vacío si no tiene el formato de SUNAT (por ejemplo, un enlace web). */
    public static Optional<DatosQrSunat> interpretar(String texto) {
        if (texto == null || texto.length() > LARGO_MAXIMO) {
            return Optional.empty();
        }
        String[] p = texto.trim().split("\\|", -1);
        if (p.length < 7) {
            return Optional.empty();
        }
        String ruc = p[0].trim();
        String serie = p[2].trim().toUpperCase();
        String numero = p[3].trim();
        if (!RUC.matcher(ruc).matches() || !PATRON_SERIE.matcher(serie).matches() || !PATRON_NUMERO.matcher(numero).matches()) {
            return Optional.empty();
        }
        return Optional.of(new DatosQrSunat(ruc, tipo(p[1].trim()), serie, Long.parseLong(numero),
                monto(p[4]), monto(p[5]), fecha(p[6].trim())));
    }

    /** Serie y número con el mismo formato que usa la IA, por ejemplo F001-000245. */
    public String serieNumero() {
        return serie + "-" + String.format("%06d", numero);
    }

    private static String tipo(String codigo) {
        return switch (codigo) {
            case "01" -> "FACTURA";
            case "03" -> "BOLETA";
            case "09" -> "GUIA";
            default -> null;
        };
    }

    private static BigDecimal monto(String valor) {
        try {
            String limpio = valor.trim().replace(",", "");
            return limpio.isEmpty() ? null : new BigDecimal(limpio);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static LocalDate fecha(String valor) {
        try {
            return valor.contains("/") ? LocalDate.parse(valor, FECHA_PERU) : LocalDate.parse(valor);
        } catch (DateTimeParseException e) {
            return null;
        }
    }
}
