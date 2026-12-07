package com.sigoc.sigoc_web.modules.abastecimiento.application.usecases;

import com.sigoc.sigoc_web.domain.models.UsuarioSesion;
import com.sigoc.sigoc_web.modules.abastecimiento.domain.models.LecturaFactura;
import com.sigoc.sigoc_web.modules.abastecimiento.domain.models.Material;
import com.sigoc.sigoc_web.modules.abastecimiento.domain.models.Proveedor;
import com.sigoc.sigoc_web.modules.abastecimiento.domain.ports.in.LeerFacturaUseCase;
import com.sigoc.sigoc_web.modules.abastecimiento.domain.ports.out.CatalogoMaterialPort;
import com.sigoc.sigoc_web.modules.abastecimiento.domain.ports.out.LectorFacturaPort;
import com.sigoc.sigoc_web.modules.abastecimiento.domain.ports.out.ProveedorPort;
import com.sigoc.sigoc_web.shared.kernel.exceptions.ReglaNegocioException;
import com.sigoc.sigoc_web.support.autorizacion.api.PoliticaAcceso;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/** Lee una factura con IA y la cruza con los proveedores y materiales ya registrados. */
public class LeerFacturaCompra implements LeerFacturaUseCase {

    static final int BYTES_MAXIMOS = 2 * 1024 * 1024;
    private static final int ITEMS_MAXIMOS = 100;
    private static final int TEXTO_MAXIMO = 200;
    private static final BigDecimal TOLERANCIA = new BigDecimal("0.10");
    private static final double PARECIDO_MINIMO = 0.6;

    private final LectorFacturaPort lector;
    private final ProveedorPort proveedores;
    private final CatalogoMaterialPort materiales;

    public LeerFacturaCompra(LectorFacturaPort lector, ProveedorPort proveedores, CatalogoMaterialPort materiales) {
        this.lector = lector;
        this.proveedores = proveedores;
        this.materiales = materiales;
    }

    @Override
    public Propuesta leer(UsuarioSesion actor, byte[] documento) {
        // Mismo permiso que registrar la compra; se comprueba antes de gastar cuota de IA.
        PoliticaAcceso.verificar(actor, PoliticaAcceso.Permiso.REGISTRAR_COMPRAS);
        LecturaFactura lectura = lector.leer(documento, tipoMime(documento));

        List<String> avisos = new ArrayList<>();
        lectura.advertencias().stream().limit(20).map(LeerFacturaCompra::recortar).forEach(avisos::add);

        Integer idProveedor = buscarProveedor(lectura.rucEmisor());
        if (idProveedor == null) {
            avisos.add("El proveedor del comprobante no está registrado o no se leyó su RUC. Elígelo o regístralo.");
        }
        String tipo = switch (String.valueOf(lectura.tipoComprobante())) {
            case "FACTURA" -> "Factura";
            case "BOLETA" -> "Boleta";
            default -> null;
        };
        if (tipo == null) {
            avisos.add("No se reconoció una factura ni una boleta. Revisa el tipo de comprobante.");
        }
        boolean enSoles = "PEN".equals(lectura.moneda());
        if (lectura.moneda() == null || lectura.moneda().isBlank()) {
            avisos.add("No se pudo reconocer la moneda: los precios no se copian. Verifica el comprobante e ingrésalos en S/.");
        } else if (!enSoles) {
            avisos.add("La moneda del comprobante no está confirmada en soles: los precios no se copian. Ingrésalos convertidos a S/.");
        }

        List<Material> catalogo = materiales.findAllActivos();
        List<Item> items = lectura.items().stream().limit(ITEMS_MAXIMOS)
                .map(linea -> new Item(
                        recortar(linea.descripcion()),
                        recortar(linea.unidad()),
                        sugerirMaterial(linea.descripcion(), catalogo),
                        positivo(linea.cantidad()),
                        enSoles ? positivo(linea.precioUnitario()) : null))
                .toList();
        if (items.isEmpty()) {
            avisos.add("No se leyó el detalle de materiales.");
        } else if (items.stream().anyMatch(i -> i.idMaterial() == null)) {
            avisos.add("Hay líneas sin un material claro del catálogo: elígelo en cada una.");
        }
        if (enSoles) {
            compararTotales(lectura, items, avisos);
        }

        return new Propuesta(idProveedor, recortar(lectura.rucEmisor()), recortar(lectura.razonSocialEmisor()),
                tipo, recortar(lectura.serieNumero()), lectura.fechaEmision(), lectura.moneda(), lectura.total(),
                lectura.verificacionQr(), items, avisos);
    }

    private static String tipoMime(byte[] b) {
        if (b == null || b.length == 0) {
            throw new ReglaNegocioException("Adjunta la foto o el PDF de la factura.");
        }
        if (b.length > BYTES_MAXIMOS) {
            throw new ReglaNegocioException("El archivo supera los 2 MB.");
        }
        if (empieza(b, 0, 0xFF, 0xD8, 0xFF)) return "image/jpeg";
        if (empieza(b, 0, 0x89, 'P', 'N', 'G')) return "image/png";
        if (empieza(b, 0, '%', 'P', 'D', 'F', '-')) return "application/pdf";
        if (empieza(b, 0, 'R', 'I', 'F', 'F') && empieza(b, 8, 'W', 'E', 'B', 'P')) return "image/webp";
        throw new ReglaNegocioException("Formato no admitido. Usa una foto JPG, PNG o WEBP, o un PDF.");
    }

    private static boolean empieza(byte[] b, int desde, int... firma) {
        if (b.length < desde + firma.length) return false;
        for (int i = 0; i < firma.length; i++) {
            if ((b[desde + i] & 0xFF) != firma[i]) return false;
        }
        return true;
    }

    private Integer buscarProveedor(String ruc) {
        if (ruc == null || ruc.isBlank()) return null;
        return proveedores.findAllActivos().stream()
                .filter(p -> ruc.equals(p.getRuc()))
                .map(Proveedor::getIdProveedor)
                .findFirst().orElse(null);
    }

    /** Proporción de palabras del material presentes en la línea; un empate no sugiere nada. */
    private static Integer sugerirMaterial(String descripcion, List<Material> catalogo) {
        Set<String> leidas = palabras(descripcion);
        Integer mejor = null;
        double puntaje = 0;
        int largo = 0;
        boolean empate = false;
        for (Material material : catalogo) {
            Set<String> propias = palabras(material.getNombre());
            if (propias.isEmpty()) continue;
            long comunes = propias.stream().filter(leidas::contains).count();
            double actual = (double) comunes / propias.size();
            if (actual < PARECIDO_MINIMO) continue;
            if (actual > puntaje || (actual == puntaje && propias.size() > largo)) {
                mejor = material.getIdMaterial();
                puntaje = actual;
                largo = propias.size();
                empate = false;
            } else if (actual == puntaje && propias.size() == largo) {
                empate = true;
            }
        }
        return empate ? null : mejor;
    }

    private static Set<String> palabras(String texto) {
        if (texto == null) return Set.of();
        String plano = Normalizer.normalize(texto, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
        return Arrays.stream(plano.split("[^a-z0-9/]+")).filter(p -> !p.isBlank()).collect(Collectors.toSet());
    }

    /** SIGOC registra el egreso como cantidad x precio: avisa si eso no iguala lo realmente facturado. */
    private static void compararTotales(LecturaFactura lectura, List<Item> items, List<String> avisos) {
        if (lectura.total() == null || items.isEmpty()
                || items.stream().anyMatch(i -> i.cantidad() == null || i.precioUnitario() == null)) {
            return;
        }
        BigDecimal suma = items.stream().map(i -> i.cantidad().multiply(i.precioUnitario()))
                .reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2, RoundingMode.HALF_UP);
        if (suma.subtract(lectura.total()).abs().compareTo(TOLERANCIA) <= 0) return;
        if (lectura.subtotal() != null && suma.subtract(lectura.subtotal()).abs().compareTo(TOLERANCIA) <= 0) {
            avisos.add("Los precios leídos no incluyen IGV: las líneas suman S/ " + suma
                    + " y el comprobante totaliza S/ " + lectura.total() + ". Corrige los precios antes de registrar.");
        } else {
            avisos.add("Las líneas suman S/ " + suma + " pero el comprobante totaliza S/ " + lectura.total() + ".");
        }
    }

    private static BigDecimal positivo(BigDecimal valor) {
        if (valor == null || valor.signum() <= 0) return null;
        BigDecimal redondeado = valor.setScale(2, RoundingMode.HALF_UP);
        return redondeado.signum() > 0 ? redondeado : null;
    }

    private static String recortar(String texto) {
        return texto == null || texto.length() <= TEXTO_MAXIMO ? texto : texto.substring(0, TEXTO_MAXIMO);
    }
}
