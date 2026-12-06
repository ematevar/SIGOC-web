package com.sigoc.inteligencia.domain.service;

import com.sigoc.inteligencia.domain.model.FacturaLeida;
import com.sigoc.inteligencia.domain.model.ItemFactura;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Revisa lo que leyó la IA con reglas fijas (RUC SUNAT, cuadre de montos, fecha).
 * No rechaza nada: devuelve advertencias para que la persona sepa qué mirar en la foto.
 * La validación definitiva la hace SIGOC al registrar la compra.
 */
public final class VerificadorFactura {

    private static final BigDecimal TASA_IGV = new BigDecimal("0.18");
    private static final BigDecimal TOLERANCIA_LINEA = new BigDecimal("0.05");
    private static final BigDecimal TOLERANCIA_TOTAL = new BigDecimal("0.10");
    private static final Pattern SERIE_NUMERO = Pattern.compile("^[A-Z0-9]{4}-\\d{1,8}$");
    private static final Set<String> PREFIJOS_RUC = Set.of("10", "15", "17", "20");
    private static final Set<String> MONEDAS = Set.of("PEN", "USD");
    private static final int[] PESOS_RUC = {5, 4, 3, 2, 7, 6, 5, 4, 3, 2};

    public FacturaLeida verificar(FacturaLeida f, LocalDate hoy) {
        List<String> adv = new ArrayList<>();
        revisarRuc(f.rucEmisor(), adv);
        revisarSerie(f.serieNumero(), adv);
        revisarFecha(f.fechaEmision(), hoy, adv);
        if (f.moneda() == null || f.moneda().isBlank()) {
            adv.add("No se pudo leer la moneda del comprobante.");
        } else if (!MONEDAS.contains(f.moneda())) {
            adv.add("Moneda no reconocida (" + f.moneda() + "). Debe ser soles o dólares.");
        }
        revisarItems(f.items(), adv);
        revisarTotales(f, adv);
        return f.conAdvertencias(adv);
    }

    static boolean rucValido(String ruc) {
        if (ruc == null || !ruc.matches("\\d{11}") || !PREFIJOS_RUC.contains(ruc.substring(0, 2))) {
            return false;
        }
        int suma = 0;
        for (int i = 0; i < 10; i++) {
            suma += (ruc.charAt(i) - '0') * PESOS_RUC[i];
        }
        int digito = 11 - (suma % 11);
        if (digito == 10) digito = 0;
        if (digito == 11) digito = 1;
        return digito == ruc.charAt(10) - '0';
    }

    private void revisarRuc(String ruc, List<String> adv) {
        if (ruc == null) {
            adv.add("No se pudo leer el RUC del emisor.");
        } else if (!rucValido(ruc)) {
            adv.add("El RUC leído (" + ruc + ") no es válido según SUNAT. Compáralo con la foto.");
        }
    }

    private void revisarSerie(String serie, List<String> adv) {
        if (serie == null) {
            adv.add("No se pudo leer la serie y el número del comprobante.");
        } else if (!SERIE_NUMERO.matcher(serie).matches()) {
            adv.add("La serie y número (" + serie + ") no tiene el formato esperado, por ejemplo F001-000245.");
        }
    }

    private void revisarFecha(LocalDate fecha, LocalDate hoy, List<String> adv) {
        if (fecha == null) {
            adv.add("No se pudo leer la fecha de emisión.");
        } else if (fecha.isAfter(hoy)) {
            adv.add("La fecha de emisión (" + fecha + ") es futura. Revisa la foto.");
        }
    }

    private void revisarItems(List<ItemFactura> items, List<String> adv) {
        if (items.isEmpty()) {
            adv.add("No se leyó ningún material o servicio del comprobante.");
            return;
        }
        for (int i = 0; i < items.size(); i++) {
            ItemFactura it = items.get(i);
            int linea = i + 1;
            if (it.descripcion() == null || it.descripcion().isBlank()) {
                adv.add("Línea " + linea + ": no se leyó la descripción.");
            }
            if (it.cantidad() == null || it.cantidad().signum() <= 0) {
                adv.add("Línea " + linea + ": la cantidad falta o no es mayor que cero.");
            }
            if (it.cantidad() != null && it.precioUnitario() != null && it.importe() != null) {
                BigDecimal calculado = it.cantidad().multiply(it.precioUnitario()).setScale(2, RoundingMode.HALF_UP);
                if (calculado.subtract(it.importe()).abs().compareTo(TOLERANCIA_LINEA) > 0) {
                    adv.add("Línea " + linea + ": cantidad × precio (" + calculado
                            + ") no coincide con el importe leído (" + it.importe() + ").");
                }
            }
        }
    }

    private void revisarTotales(FacturaLeida f, List<String> adv) {
        if (f.total() == null) {
            adv.add("No se pudo leer el total del comprobante.");
            return;
        }
        if (f.subtotal() != null && f.igv() != null) {
            if (f.subtotal().add(f.igv()).subtract(f.total()).abs().compareTo(TOLERANCIA_TOTAL) > 0) {
                adv.add("Subtotal + IGV no coincide con el total.");
            }
            BigDecimal igvEsperado = f.subtotal().multiply(TASA_IGV).setScale(2, RoundingMode.HALF_UP);
            if (f.igv().signum() > 0 && igvEsperado.subtract(f.igv()).abs().compareTo(TOLERANCIA_TOTAL) > 0) {
                adv.add("El IGV leído (" + f.igv() + ") no es el 18 % del subtotal (" + igvEsperado + ").");
            }
        }
        BigDecimal sumaItems = BigDecimal.ZERO;
        for (ItemFactura it : f.items()) {
            if (it.importe() == null) return;
            sumaItems = sumaItems.add(it.importe());
        }
        if (!f.items().isEmpty() && !cuadra(sumaItems, f.subtotal()) && !cuadra(sumaItems, f.total())) {
            adv.add("La suma de las líneas (" + sumaItems.setScale(2, RoundingMode.HALF_UP)
                    + ") no coincide con el subtotal ni con el total.");
        }
    }

    private static boolean cuadra(BigDecimal a, BigDecimal b) {
        return b != null && a.subtract(b).abs().compareTo(TOLERANCIA_TOTAL) <= 0;
    }
}
