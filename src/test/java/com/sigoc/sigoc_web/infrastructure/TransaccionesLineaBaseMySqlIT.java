package com.sigoc.sigoc_web.infrastructure;
import com.sigoc.sigoc_web.modules.cobranza.domain.models.Pago;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.in.GestionarCobranzaUseCase;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.in.ProcesarPagoTarjetaUseCase;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.ComprobantePort;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.PagoPort;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.ValorizacionPort;
import com.sigoc.sigoc_web.modules.personal.domain.ports.in.GestionarPlanillaUseCase;
import com.sigoc.sigoc_web.modules.abastecimiento.domain.ports.in.GestionarCompraUseCase;
import com.sigoc.sigoc_web.modules.abastecimiento.domain.ports.out.CompraPort;
import com.sigoc.sigoc_web.modules.abastecimiento.domain.ports.out.StockMaterialPort;
import com.sigoc.sigoc_web.modules.finanzas.domain.ports.out.EgresoPort;
import com.sigoc.sigoc_web.modules.finanzas.domain.ports.out.IngresoPort;

import com.sigoc.sigoc_web.shared.kernel.exceptions.PagoRechazadoException;
import com.sigoc.sigoc_web.domain.models.*;
import com.sigoc.sigoc_web.domain.ports.in.*;
import com.sigoc.sigoc_web.domain.ports.out.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.time.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Invoca los beans reales de CasosUsoConfig, sin una TX envolvente del test. */
@SpringBootTest
@Testcontainers(disabledWithoutDocker = true)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class TransaccionesLineaBaseMySqlIT {
    @Container static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.0.36").withDatabaseName("fase0_tx");
    @DynamicPropertySource static void base(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", MYSQL::getJdbcUrl);
        r.add("spring.datasource.username", MYSQL::getUsername);
        r.add("spring.datasource.password", MYSQL::getPassword);
        r.add("spring.datasource.driver-class-name", () -> "com.mysql.cj.jdbc.Driver");
        r.add("spring.jpa.database-platform", () -> "org.hibernate.dialect.MySQLDialect");
        r.add("spring.jpa.hibernate.ddl-auto", () -> "create-drop");
    }
    @Autowired JdbcTemplate jdbc;
    @Autowired Clock clock;
    @Autowired GestionarCompraUseCase compras;
    @Autowired GestionarPlanillaUseCase planillas;
    @Autowired GestionarCobranzaUseCase cobros;
    @Autowired ProcesarPagoTarjetaUseCase tarjetas;
    @MockitoSpyBean EgresoPort egresos;
    @MockitoSpyBean IngresoPort ingresos;
    @MockitoSpyBean PagoPort pagos;
    @MockitoSpyBean ComprobantePort comprobantes;
    @MockitoSpyBean ValorizacionPort valorizaciones;
    @MockitoSpyBean CompraPort compraPort;
    @MockitoSpyBean StockMaterialPort materiales;
    private static final UsuarioSesion ALM = new UsuarioSesion(3,"alm","Almacen",RolSistema.ALMACENERO,false);
    private static final UsuarioSesion CONT = new UsuarioSesion(4,"cont","Contador",RolSistema.CONTADOR,false);

    @BeforeEach void datos() {
        MySqlLineaBaseDatos.reiniciar(jdbc, clock);
        MySqlLineaBaseDatos.comprobante(jdbc, clock);
    }

    @Test void falloEnEgresoRevierteCabeceraDetalleYStockDeCompra() {
        doThrow(new IllegalStateException("fallo egreso F0")).when(egresos).guardar(any());
        RuntimeException error = assertThrows(RuntimeException.class, () -> compras.registrar(ALM,400,100,300,"Factura","F0-COMPRA",
                LocalDate.now(clock).minusDays(2),new BigDecimal("2"),new BigDecimal("5")));
        assertEquals("fallo egreso F0", raiz(error).getMessage());
        assertEquals(0L, contar("compra_material"));
        assertEquals(0L, contar("detalle_compra"));
        assertEquals(0L, contar("egreso"));
        assertEquals(0, new BigDecimal("100").compareTo(jdbc.queryForObject("SELECT stock_actual FROM material WHERE id_material=300",BigDecimal.class)));
    }

    @Test void falloEnSegundoEgresoRevierteCierreYPrimerEgresoDePlanilla() {
        AtomicInteger llamadas = new AtomicInteger();
        doAnswer(i -> {
            if (llamadas.incrementAndGet() == 2) throw new IllegalStateException("segundo egreso F0");
            return i.callRealMethod();
        }).when(egresos).guardar(any());
        LocalDate fecha = LocalDate.now(clock).minusDays(2);
        RuntimeException error = assertThrows(RuntimeException.class, () -> planillas.cerrar(CONT,100,fecha,fecha));
        assertEquals("segundo egreso F0", raiz(error).getMessage());
        assertEquals(2, llamadas.get());
        assertEquals(0L, contar("cierre_planilla"));
        assertEquals(0L, contar("egreso"));
        assertEquals(2L, contar("asistencia"));
    }

    @Test void falloDespuesDeGuardarIngresoReviertePagoIngresoYEstados() {
        doAnswer(i -> { i.callRealMethod(); throw new IllegalStateException("tras ingreso F0"); }).when(ingresos).guardar(any());
        RuntimeException error = assertThrows(RuntimeException.class, () -> cobrar());
        assertEquals("tras ingreso F0", raiz(error).getMessage());
        assertEquals(0L, contar("pago"));
        assertEquals(0L, contar("ingreso"));
        assertEquals("EMITIDO", estado("comprobante"));
        assertEquals("FACTURADA", estado("valorizacion"));
    }

    @Test void pagoAprobadoConservaReferenciasCruzadasYEstados() {
        Pago pago = cobrar();
        assertEquals(1L, contar("pago")); assertEquals(1L, contar("ingreso"));
        assertEquals(pago.getIdPago(), jdbc.queryForObject("SELECT id_pago FROM ingreso",Integer.class));
        assertEquals(pago.getIdIngresoGenerado(), jdbc.queryForObject("SELECT id_ingreso FROM ingreso",Integer.class));
        assertEquals("PAGADO", estado("comprobante")); assertEquals("PAGADA", estado("valorizacion"));
    }

    @Test void rechazoDeTarjetaSeConfirmaAunqueSePropagueLaExcepcion() {
        assertThrows(PagoRechazadoException.class, () -> tarjetas.cobrarTarjetaPublica("fase0-codigo",
                "4000000000000002","JUAN PEREZ","12/39","123"));
        assertEquals(1L, contar("pago")); assertEquals("RECHAZADO", estado("pago"));
        assertEquals(0L, contar("ingreso")); assertEquals("EMITIDO", estado("comprobante"));
        assertTrue(jdbc.queryForObject("SELECT COUNT(*) FROM auditoria_evento WHERE accion='PAGO_TARJETA_RECHAZADO'",Long.class) > 0);
    }

    private Pago cobrar() { return cobros.registrarPagoInterno(CONT,100,700,800,new BigDecimal("118"),"TRANSFERENCIA_SIMULADA","F0-OP"); }
    private long contar(String tabla) { return jdbc.queryForObject("SELECT COUNT(*) FROM "+tabla,Long.class); }
    private String estado(String tabla) { return jdbc.queryForObject("SELECT estado FROM "+tabla,String.class); }
    private Throwable raiz(Throwable error) {
        while (error.getCause() != null) error = error.getCause();
        return error;
    }
    @ParameterizedTest @ValueSource(strings={"pago","enlace","comprobante","valorizacion"})
    void falloTrasCadaEscrituraDePagoRevierteLaConsolidacion(String etapa){
        AtomicInteger escrituras=new AtomicInteger();
        if(etapa.equals("pago") || etapa.equals("enlace")) doAnswer(i->{
            Object resultado=i.callRealMethod();
            if(escrituras.incrementAndGet()==(etapa.equals("pago")?1:2)) throw new IllegalStateException("frontera "+etapa);
            return resultado;
        }).when(pagos).guardar(any());
        if(etapa.equals("comprobante")) doAnswer(i->{i.callRealMethod();throw new IllegalStateException("frontera "+etapa);}).when(comprobantes).guardar(any());
        if(etapa.equals("valorizacion")) doAnswer(i->{i.callRealMethod();throw new IllegalStateException("frontera "+etapa);}).when(valorizaciones).guardar(any());
        var error=assertThrows(RuntimeException.class,this::cobrar);
        assertEquals("frontera "+etapa,raiz(error).getMessage());
        assertEquals(0L,contar("pago"));assertEquals(0L,contar("ingreso"));
        assertEquals("EMITIDO",estado("comprobante"));assertEquals("FACTURADA",estado("valorizacion"));
    }
    @ParameterizedTest @ValueSource(strings={"compra","stock","egreso"})
    void falloTrasFronterasDeCompraRevierteDosDetallesStockYEgreso(String etapa){
        jdbc.update("INSERT INTO material(id_material,nombre,unidad_medida,stock_actual,stock_minimo,costo_unitario_ref,activo) VALUES(301,'Segundo','u',100,10,5,1)");
        if(etapa.equals("compra")) doAnswer(i->{i.callRealMethod();throw new IllegalStateException("frontera "+etapa);}).when(compraPort).guardarCompraConDetalles(any(),any());
        AtomicInteger stock=new AtomicInteger();
        if(etapa.equals("stock")) doAnswer(i->{i.callRealMethod();if(stock.incrementAndGet()==2) throw new IllegalStateException("frontera "+etapa);return null;}).when(materiales).actualizarStock(any(),any(),any());
        if(etapa.equals("egreso")) doAnswer(i->{i.callRealMethod();throw new IllegalStateException("frontera "+etapa);}).when(egresos).guardar(any());
        var error=assertThrows(RuntimeException.class,()->compras.registrarConItems(ALM,400,100,"Factura","F1-MULTI",LocalDate.now(clock).minusDays(2),java.util.List.of(
                new GestionarCompraUseCase.ItemCompra(301,new BigDecimal("3"),new BigDecimal("5")),
                new GestionarCompraUseCase.ItemCompra(300,new BigDecimal("2"),new BigDecimal("5")))));
        assertEquals("frontera "+etapa,raiz(error).getMessage());
        for(String tabla:new String[]{"compra_material","detalle_compra","egreso"}) assertEquals(0L,contar(tabla));
        assertEquals(200,jdbc.queryForObject("SELECT SUM(stock_actual) FROM material",Integer.class));
        assertEquals(10,jdbc.queryForObject("SELECT SUM(costo_unitario_ref) FROM material",Integer.class));
    }
    @ParameterizedTest @ValueSource(ints={1,2})
    void falloDespuesDeEgresoPlanillaRevierteTodosLosAsientos(int posicion){
        AtomicInteger llamadas=new AtomicInteger();
        doAnswer(i->{Object resultado=i.callRealMethod();if(llamadas.incrementAndGet()==posicion)throw new IllegalStateException("frontera planilla");return resultado;}).when(egresos).guardar(any());
        LocalDate fecha=LocalDate.now(clock).minusDays(2);
        var error=assertThrows(RuntimeException.class,()->planillas.cerrar(CONT,100,fecha,fecha));
        assertEquals("frontera planilla",raiz(error).getMessage());
        assertEquals(0L,contar("cierre_planilla"));assertEquals(0L,contar("egreso"));
    }
    @Test void compraMultitemConservaOrdenDeLocksYUnSoloEgreso(){
        jdbc.update("INSERT INTO material(id_material,nombre,unidad_medida,stock_actual,stock_minimo,costo_unitario_ref,activo) VALUES(301,'Segundo','u',100,10,5,1)");
        var compra=compras.registrarConItems(ALM,400,100,"Factura","F1-OK",LocalDate.now(clock).minusDays(2),java.util.List.of(
                new GestionarCompraUseCase.ItemCompra(301,new BigDecimal("3"),new BigDecimal("5")),
                new GestionarCompraUseCase.ItemCompra(300,new BigDecimal("2"),new BigDecimal("5"))));
        assertEquals(1L,contar("compra_material"));assertEquals(2L,contar("detalle_compra"));assertEquals(1L,contar("egreso"));
        assertEquals(compra.getIdCompra(),jdbc.queryForObject("SELECT id_compra FROM egreso",Integer.class));
        assertEquals(0,new BigDecimal("25.00").compareTo(jdbc.queryForObject("SELECT monto FROM egreso",BigDecimal.class)));
        assertEquals("Compra Factura F1-OK",jdbc.queryForObject("SELECT concepto FROM egreso",String.class));
        assertEquals(102,jdbc.queryForObject("SELECT stock_actual FROM material WHERE id_material=300",Integer.class));
        assertEquals(103,jdbc.queryForObject("SELECT stock_actual FROM material WHERE id_material=301",Integer.class));
        var orden=inOrder(materiales,compraPort,egresos);
        orden.verify(materiales).findByIdParaActualizar(300);orden.verify(materiales).findByIdParaActualizar(301);
        orden.verify(compraPort).guardarCompraConDetalles(any(),any());
        orden.verify(materiales).actualizarStock(eq(300),any(),any());orden.verify(materiales).actualizarStock(eq(301),any(),any());
        orden.verify(egresos).guardar(any());
    }
    @Test void tarjetaAprobadaConservaIngresoUnicoVinculosYEstados(){
        var pago=tarjetas.cobrarTarjetaPublica("fase0-codigo","4111111111111111","JUAN PEREZ","12/39","123");
        assertEquals(1L,contar("pago"));assertEquals(1L,contar("ingreso"));
        assertEquals(pago.getIdPago(),jdbc.queryForObject("SELECT id_pago FROM ingreso",Integer.class));
        assertEquals(pago.getIdIngresoGenerado(),jdbc.queryForObject("SELECT id_ingreso FROM ingreso",Integer.class));
        assertEquals("PAGADO",estado("comprobante"));assertEquals("PAGADA",estado("valorizacion"));
    }
}
