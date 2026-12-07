package com.sigoc.sigoc_web.application.usecases;
import com.sigoc.sigoc_web.modules.abastecimiento.application.usecases.GestionarCompra;
import com.sigoc.sigoc_web.modules.abastecimiento.application.usecases.GestionarConsumo;
import com.sigoc.sigoc_web.modules.abastecimiento.domain.models.CompraMaterial;
import com.sigoc.sigoc_web.modules.abastecimiento.domain.models.ConsumoMaterial;
import com.sigoc.sigoc_web.modules.abastecimiento.domain.models.DetalleCompra;
import com.sigoc.sigoc_web.modules.abastecimiento.domain.models.Material;
import com.sigoc.sigoc_web.modules.abastecimiento.domain.models.Proveedor;
import com.sigoc.sigoc_web.modules.abastecimiento.domain.ports.out.CompraPort;
import com.sigoc.sigoc_web.modules.abastecimiento.domain.ports.out.ConsumoPort;
import com.sigoc.sigoc_web.modules.abastecimiento.domain.ports.out.ProveedorPort;
import com.sigoc.sigoc_web.modules.finanzas.application.usecases.RegistrarFinanzasPorOrigen;
import com.sigoc.sigoc_web.modules.finanzas.domain.models.Egreso;
import com.sigoc.sigoc_web.modules.finanzas.domain.ports.out.EgresoPort;
import com.sigoc.sigoc_web.modules.obras.domain.models.Obra;
import com.sigoc.sigoc_web.modules.obras.domain.models.Partida;
import com.sigoc.sigoc_web.modules.obras.domain.ports.out.PartidaPort;
import com.sigoc.sigoc_web.fixtures.PuentesObrasPrueba;

import com.sigoc.sigoc_web.fixtures.ObrasPrueba;
import com.sigoc.sigoc_web.fixtures.MaterialesPrueba;
import com.sigoc.sigoc_web.shared.kernel.exceptions.AccesoDenegadoException;
import com.sigoc.sigoc_web.shared.kernel.exceptions.ReglaNegocioException;
import com.sigoc.sigoc_web.domain.models.*;
import com.sigoc.sigoc_web.modules.abastecimiento.domain.ports.in.GestionarCompraUseCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class ComprasConsumosTest {

    private ComprasFake compraPort;
    private ConsumosFake consumoPort;
    private EgresosFake egresoPort;
    private ProveedoresFake proveedorPort;
    private ObrasFake obraPort;
    private PartidasFake partidaPort;
    private MaterialesFake materialPort;

    private GestionarCompra gestionarCompra;
    private GestionarConsumo gestionarConsumo;

    private final Clock clock = Clock.fixed(Instant.parse("2026-10-15T12:00:00Z"), ZoneOffset.UTC);
    private final UsuarioSesion admin = new UsuarioSesion(1, "admin", "Admin", RolSistema.ADMIN, false);
    private final UsuarioSesion gerente = new UsuarioSesion(2, "gerente", "Gerente", RolSistema.GERENTE, false);
    private final UsuarioSesion residente = new UsuarioSesion(3, "res", "Residente", RolSistema.RESIDENTE, false);
    private final UsuarioSesion almacenero = new UsuarioSesion(4, "alm", "Almacenero", RolSistema.ALMACENERO, false);

    @BeforeEach
    void setUp() {
        compraPort = new ComprasFake();
        consumoPort = new ConsumosFake();
        egresoPort = new EgresosFake();
        proveedorPort = new ProveedoresFake();
        obraPort = new ObrasFake();
        partidaPort = new PartidasFake();
        materialPort = new MaterialesFake();

        gestionarCompra = new GestionarCompra(compraPort, proveedorPort,PuentesObrasPrueba.lectura(obraPort), materialPort, new RegistrarFinanzasPorOrigen(null, egresoPort), clock);
        gestionarConsumo = new GestionarConsumo(consumoPort, materialPort,PuentesObrasPrueba.partidas(partidaPort),PuentesObrasPrueba.lectura(obraPort), clock);

        proveedorPort.datos.put(1, new Proveedor(1, "Proveedora SAC", "20123456789", null, null, true));
        obraPort.datos.put(1, new Obra(1, "Colegio", "MINEDU", "Lima",
                new BigDecimal("100000"), LocalDate.of(2026, 9, 1), LocalDate.of(2027, 5, 31),
                "En Ejecución", true, null));
        partidaPort.datos.put(1, new Partida(1, 1, "Zapatas", "m3", new BigDecimal("100"), new BigDecimal("50"), true, null));
        materialPort.datos.put(1, new Material(1, "Cemento", "bolsa",
                new BigDecimal("10.00"), new BigDecimal("20.00"), new BigDecimal("28.00"), true, null));
    }

    // ---------- CU-07 Compras ----------

    @Test
    void compraSoloAlmaceneroYGeneraStockYEgreso() {
        LocalDate hoy = LocalDate.of(2026, 10, 15);
        assertThrows(AccesoDenegadoException.class,
                () -> gestionarCompra.registrar(residente, 1, 1, 1, "Factura", "F001-1",
                        hoy, new BigDecimal("50"), new BigDecimal("30")));
        assertThrows(AccesoDenegadoException.class,
                () -> gestionarCompra.registrar(admin, 1, 1, 1, "Factura", "F001-1",
                        hoy, new BigDecimal("50"), new BigDecimal("30")));
        assertThrows(ReglaNegocioException.class,
                () -> gestionarCompra.registrar(almacenero, 1, 1, 1, "Guia", "F001-1",
                        hoy, new BigDecimal("50"), new BigDecimal("30")));

        CompraMaterial compra = gestionarCompra.registrar(almacenero, 1, 1, 1, "Factura", "F001-1",
                hoy, new BigDecimal("50"), new BigDecimal("32.50"));
        assertEquals(new BigDecimal("1625.00"), compra.getTotal());
        assertEquals(new BigDecimal("60.00"), materialPort.datos.get(1).getStockActual());
        assertEquals(new BigDecimal("32.50"), materialPort.datos.get(1).getCostoUnitarioRef());
        assertEquals(1, egresoPort.datos.size());
        assertEquals("Material", egresoPort.datos.get(0).getTipoEgreso());
        assertEquals(compra.getIdCompra(), egresoPort.datos.get(0).getIdCompra());

        assertThrows(ReglaNegocioException.class,
                () -> gestionarCompra.registrar(almacenero, 1, 1, 1, "Factura", "f001-1",
                        hoy, new BigDecimal("5"), new BigDecimal("30")));
    }

    @Test
    void compraMultiItemValidaDuplicadosYActualizaStockYTotales() {
        LocalDate hoy = LocalDate.of(2026, 10, 15);
        materialPort.datos.put(2, new Material(2, "Fierro 1/2", "var",
                new BigDecimal("5.00"), new BigDecimal("2.00"), new BigDecimal("35.00"), true, null));

        assertThrows(ReglaNegocioException.class,
                () -> gestionarCompra.registrarConItems(almacenero, 1, 1, "Boleta", "B001-1", hoy, List.of(
                        new GestionarCompraUseCase.ItemCompra(1, new BigDecimal("2"), new BigDecimal("25")),
                        new GestionarCompraUseCase.ItemCompra(1, new BigDecimal("3"), new BigDecimal("26"))
                )));

        CompraMaterial multi = gestionarCompra.registrarConItems(almacenero, 1, 1, "Factura", "F001-99", hoy, List.of(
                new GestionarCompraUseCase.ItemCompra(1, new BigDecimal("4"), new BigDecimal("30")),
                new GestionarCompraUseCase.ItemCompra(2, new BigDecimal("10"), new BigDecimal("40"))
        ));

        assertEquals(new BigDecimal("520.00"), multi.getTotal());
        assertEquals(new BigDecimal("14.00"), materialPort.datos.get(1).getStockActual());
        assertEquals(new BigDecimal("30.00"), materialPort.datos.get(1).getCostoUnitarioRef());
        assertEquals(new BigDecimal("15.00"), materialPort.datos.get(2).getStockActual());
        assertEquals(new BigDecimal("40.00"), materialPort.datos.get(2).getCostoUnitarioRef());
        assertEquals(1, egresoPort.datos.size());
        assertEquals(new BigDecimal("520.00"), egresoPort.datos.get(0).getMonto());
        assertEquals(2, compraPort.ultimosDetalles);
    }

    // ---------- CU-08 Consumos ----------

    @Test
    void consumoSoloResidenteValidaStockYDisparaAlerta() {
        LocalDate hoy = LocalDate.of(2026, 10, 15);
        materialPort.datos.get(1).setStockActual(new BigDecimal("30.00"));

        assertThrows(AccesoDenegadoException.class,
                () -> gestionarConsumo.registrar(almacenero, 1, 1, hoy, new BigDecimal("5")));
        assertThrows(ReglaNegocioException.class,
                () -> gestionarConsumo.registrar(residente, 1, 1, hoy, new BigDecimal("35")));

        var r1 = gestionarConsumo.registrar(residente, 1, 1, hoy, new BigDecimal("5"));
        assertEquals(new BigDecimal("25.00"), r1.stockResultante());
        assertFalse(r1.alertaStockMinimo());

        var r2 = gestionarConsumo.registrar(residente, 1, 1, hoy, new BigDecimal("5"));
        assertEquals(new BigDecimal("20.00"), r2.stockResultante());
        assertTrue(r2.alertaStockMinimo());

        assertEquals(new BigDecimal("10.00"),
                gestionarConsumo.obtenerAcumulado(gerente, 1, 1));
    }

    @Test
    void consumoBloqueadoEnObraCerrada() {
        obraPort.datos.get(1).setEstado("Finalizada");
        assertThrows(ReglaNegocioException.class,
                () -> gestionarConsumo.registrar(residente, 1, 1, LocalDate.of(2026, 10, 15), new BigDecimal("2")));
    }

    // ---------- Fakes ----------

    static final class ComprasFake implements CompraPort {
        final List<CompraMaterial> compras = new ArrayList<>();
        int seq = 1;
        int ultimosDetalles = 0;

        @Override public List<CompraMaterial> findAllActivas() { return compras; }
        @Override public boolean existsByProveedorYComprobante(Integer idProveedor, String numeroComprobante) {
            return compras.stream().anyMatch(c -> Objects.equals(c.getIdProveedor(), idProveedor)
                    && c.getNumeroComprobante().equalsIgnoreCase(numeroComprobante));
        }
        @Override public CompraMaterial guardarCompraConDetalle(CompraMaterial compra, DetalleCompra detalle) {
            return guardarCompraConDetalles(compra, List.of(detalle));
        }
        @Override public CompraMaterial guardarCompraConDetalles(CompraMaterial compra, List<DetalleCompra> detalles) {
            if (detalles == null || detalles.isEmpty()) {
                throw new IllegalArgumentException("Se requiere al menos un detalle de compra.");
            }
            compra.setIdCompra(seq++);
            ultimosDetalles = detalles.size();
            compras.add(compra);
            return compra;
        }
    }

    private static final class ConsumosFake implements ConsumoPort {
        final List<ConsumoMaterial> consumos = new ArrayList<>();
        int seq = 1;

        @Override public List<ConsumoMaterial> findAllActivos() { return consumos; }
        @Override public List<ConsumoMaterial> findActivosByPartida(Integer idPartida) { return consumos; }
        @Override public BigDecimal sumaCantidadPorPartidaYMaterial(Integer idPartida, Integer idMaterial) {
            return consumos.stream()
                    .filter(c -> Objects.equals(c.getIdPartida(), idPartida) && Objects.equals(c.getIdMaterial(), idMaterial))
                    .map(ConsumoMaterial::getCantidad)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
        }
        @Override public ConsumoMaterial guardar(ConsumoMaterial consumo) {
            consumo.setIdConsumo(seq++);
            consumos.add(consumo);
            return consumo;
        }
    }

    private static final class EgresosFake implements EgresoPort {
        final List<Egreso> datos = new ArrayList<>();
        int seq = 1;

        @Override public List<Egreso> findAllActivos() { return datos; }
        @Override public List<Egreso> findActivosByObra(Integer idObra) { return datos; }
        @Override public Egreso guardar(Egreso egreso) {
            egreso.setIdEgreso(seq++);
            datos.add(egreso);
            return egreso;
        }
    }

    private static final class ProveedoresFake implements ProveedorPort {
        final Map<Integer, Proveedor> datos = new LinkedHashMap<>();
        @Override public List<Proveedor> findAllActivos() { return List.of(); }
        @Override public Optional<Proveedor> findById(Integer id) { return Optional.ofNullable(datos.get(id)); }
        @Override public boolean existsByRuc(String ruc, Integer idExcluir) { return false; }
        @Override public Proveedor guardar(Proveedor p) { return p; }
        @Override public void desactivar(Integer id) {}
    }

    private static final class ObrasFake implements ObrasPrueba {
        // Doble unitario sin garantia de bloqueo de BD.
        @Override public Optional<Obra> findByIdParaActualizar(Integer id) { return findById(id); }

        final Map<Integer, Obra> datos = new LinkedHashMap<>();
        @Override public List<Obra> findAllActivas() { return List.of(); }
        @Override public Optional<Obra> findById(Integer id) { return Optional.ofNullable(datos.get(id)); }
        @Override public Obra guardar(Obra o) { return o; }
        @Override public void desactivar(Integer id) {}
        @Override public void cerrar(Integer id) {}
    }

    private static final class PartidasFake implements PartidaPort {
        @Override public java.util.Optional<Partida> findByIdParaActualizar(Integer id) { return findById(id); }
        final Map<Integer, Partida> datos = new LinkedHashMap<>();
        @Override public List<Partida> findAllActivas() { return List.of(); }
        @Override public List<Partida> findActivasByObra(Integer id) { return List.of(); }
        @Override public Optional<Partida> findById(Integer id) { return Optional.ofNullable(datos.get(id)); }
        @Override public BigDecimal sumaPesosActivos(Integer idObra, Integer idEx) { return BigDecimal.ZERO; }
        @Override public Partida guardar(Partida p) { return p; }
        @Override public void desactivar(Integer id) {}
    }

    private static final class MaterialesFake implements MaterialesPrueba {
        // Doble unitario sin garantia de bloqueo de BD.
        @Override public Optional<Material> findByIdParaActualizar(Integer id) { return findById(id); }

        final Map<Integer, Material> datos = new LinkedHashMap<>();
        @Override public List<Material> findAllActivos() { return List.of(); }
        @Override public List<Material> findAlertasStockMinimo() { return List.of(); }
        @Override public Optional<Material> findById(Integer id) { return Optional.ofNullable(datos.get(id)); }
        @Override public Material guardar(Material m) { return m; }
        @Override public void actualizarStock(Integer id, BigDecimal nuevoStock, BigDecimal nuevoCostoRef) {
            Material m = datos.get(id);
            m.setStockActual(nuevoStock);
            if (nuevoCostoRef != null) {
                m.setCostoUnitarioRef(nuevoCostoRef);
            }
        }
        @Override public void desactivar(Integer id) {}
    }
}
