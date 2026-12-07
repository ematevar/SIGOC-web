package com.sigoc.sigoc_web.application.usecases;

import com.sigoc.sigoc_web.domain.models.RolSistema;
import com.sigoc.sigoc_web.domain.models.UsuarioSesion;
import com.sigoc.sigoc_web.modules.abastecimiento.application.usecases.LeerFacturaCompra;
import com.sigoc.sigoc_web.modules.abastecimiento.domain.models.LecturaFactura;
import com.sigoc.sigoc_web.modules.abastecimiento.domain.models.Material;
import com.sigoc.sigoc_web.modules.abastecimiento.domain.models.Proveedor;
import com.sigoc.sigoc_web.modules.abastecimiento.domain.ports.out.CatalogoMaterialPort;
import com.sigoc.sigoc_web.modules.abastecimiento.domain.ports.out.LectorFacturaPort;
import com.sigoc.sigoc_web.modules.abastecimiento.domain.ports.out.ProveedorPort;
import com.sigoc.sigoc_web.shared.kernel.exceptions.AccesoDenegadoException;
import com.sigoc.sigoc_web.shared.kernel.exceptions.ReglaNegocioException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class LeerFacturaCompraTest {

    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0};
    private static final UsuarioSesion ALMACENERO = new UsuarioSesion(3, "alm", "A", RolSistema.ALMACENERO, false);

    private final LectorFacturaPort lector = mock(LectorFacturaPort.class);
    private final ProveedorPort proveedores = mock(ProveedorPort.class);
    private final CatalogoMaterialPort materiales = mock(CatalogoMaterialPort.class);
    private final LeerFacturaCompra caso = new LeerFacturaCompra(lector, proveedores, materiales);

    private void catalogo() {
        when(proveedores.findAllActivos()).thenReturn(List.of(
                new Proveedor(7, "Ferretería Los Andes", "20131312955", null, null, true)));
        when(materiales.findAllActivos()).thenReturn(List.of(
                material(1, "Cemento Portland"), material(2, "Arena fina"), material(3, "Arena gruesa")));
    }

    private static Material material(int id, String nombre) {
        return new Material(id, nombre, "und", BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, true, null);
    }

    private static LecturaFactura lectura(String moneda, String subtotal, String total, LecturaFactura.Linea... lineas) {
        return new LecturaFactura("20131312955", "Los Andes SAC", "FACTURA", "F001-000245",
                LocalDate.of(2026, 11, 28), moneda, List.of(lineas), new BigDecimal(subtotal), null,
                new BigDecimal(total), List.of(), "SIN_QR");
    }

    private static LecturaFactura.Linea linea(String descripcion, String cantidad, String precio) {
        return new LecturaFactura.Linea(descripcion, "und", new BigDecimal(cantidad), new BigDecimal(precio));
    }

    @Test
    void sugiereProveedorYMaterialSinAdivinarEnCasosAmbiguos() {
        catalogo();
        when(lector.leer(any(), org.mockito.ArgumentMatchers.eq("image/jpeg"))).thenReturn(lectura("PEN", "30", "30",
                linea("CEMENTO PORTLAND TIPO I", "1", "20"), linea("Arena", "1", "10")));

        var propuesta = caso.leer(ALMACENERO, JPEG);

        assertEquals(7, propuesta.idProveedor());
        assertEquals("Factura", propuesta.tipoComprobante());
        assertEquals(1, propuesta.items().get(0).idMaterial());
        assertNull(propuesta.items().get(1).idMaterial(), "'Arena' no distingue fina de gruesa");
        assertTrue(propuesta.advertencias().stream().anyMatch(a -> a.contains("elígelo")));
    }

    @Test
    void avisaCuandoLosPreciosNoIncluyenIgv() {
        catalogo();
        when(lector.leer(any(), any())).thenReturn(lectura("PEN", "100.00", "118.00",
                linea("Cemento Portland", "4", "25")));

        var propuesta = caso.leer(ALMACENERO, JPEG);

        assertTrue(propuesta.advertencias().stream().anyMatch(a -> a.contains("no incluyen IGV")),
                propuesta.advertencias().toString());
        assertEquals(new BigDecimal("25.00"), propuesta.items().getFirst().precioUnitario(), "no corrige solo");
    }

    @Test
    void noCopiaPreciosEnOtraMoneda() {
        catalogo();
        when(lector.leer(any(), any())).thenReturn(lectura("USD", "10", "11.80",
                linea("Cemento Portland", "1", "10")));

        var propuesta = caso.leer(ALMACENERO, JPEG);

        assertNull(propuesta.items().getFirst().precioUnitario());
        assertTrue(propuesta.advertencias().stream().anyMatch(a -> a.contains("no está confirmada en soles")));
    }

    @Test
    void noCopiaPreciosSinMonedaExplicitaEnSoles() {
        catalogo();
        for (String moneda : new String[]{null, "", " ", "EUR", "PEN?"}) {
            when(lector.leer(any(), any())).thenReturn(lectura(moneda, "10", "10",
                    linea("Cemento Portland", "1", "10")));

            var propuesta = caso.leer(ALMACENERO, JPEG);

            assertNull(propuesta.items().getFirst().precioUnitario(), "Moneda: " + moneda);
            assertTrue(propuesta.advertencias().stream().anyMatch(a -> a.contains("moneda")),
                    propuesta.advertencias().toString());
        }
    }

    @Test
    void soloElAlmaceneroGastaCuotaDeIa() {
        for (RolSistema rol : RolSistema.values()) {
            if (rol == RolSistema.ALMACENERO) continue;
            var actor = new UsuarioSesion(1, "u", "U", rol, false);
            assertThrows(AccesoDenegadoException.class, () -> caso.leer(actor, JPEG), rol.name());
        }
        verifyNoInteractions(lector);
    }

    @Test
    void rechazaArchivosNoAdmitidosAntesDeEnviarlos() {
        for (byte[] archivo : new byte[][]{
                new byte[0], "<html>".getBytes(), "MZ ejecutable".getBytes(), new byte[2 * 1024 * 1024 + 1]}) {
            assertThrows(ReglaNegocioException.class, () -> caso.leer(ALMACENERO, archivo));
        }
        verifyNoInteractions(lector);
    }
}
