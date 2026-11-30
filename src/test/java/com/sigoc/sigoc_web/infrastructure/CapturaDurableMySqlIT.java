package com.sigoc.sigoc_web.infrastructure;
import com.sigoc.sigoc_web.domain.models.*;
import com.sigoc.sigoc_web.domain.exceptions.*;
import com.sigoc.sigoc_web.domain.ports.in.*;
import com.sigoc.sigoc_web.domain.ports.out.*;
import com.sigoc.sigoc_web.domain.ports.out.PasarelaPagoExternaPort.ResultadoCaptura;
import com.sigoc.sigoc_web.application.usecases.CapturaExternaConmutada;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.*;
import org.springframework.test.context.bean.override.mockito.*;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.*;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;
@SpringBootTest(properties={"sigoc.pago.modo-captura=DURABLE","spring.sql.init.mode=always",
        "spring.sql.init.schema-locations=file:sql/sigoc_web_migracion_v4_captura.sql"})
@Testcontainers(disabledWithoutDocker = true)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class CapturaDurableMySqlIT {
    @Container static final MySQLContainer<?> MYSQL=new MySQLContainer<>("mysql:8.0.36").withDatabaseName("fase2_durable");
    @DynamicPropertySource static void base(DynamicPropertyRegistry r){
        r.add("spring.datasource.url",MYSQL::getJdbcUrl);
        r.add("spring.datasource.username",MYSQL::getUsername);
        r.add("spring.datasource.password",MYSQL::getPassword);
        r.add("spring.datasource.driver-class-name",()->"com.mysql.cj.jdbc.Driver");
        r.add("spring.jpa.database-platform",()->"org.hibernate.dialect.MySQLDialect");
        r.add("spring.jpa.hibernate.ddl-auto",()->"create-drop");
    }
    @Autowired JdbcTemplate jdbc;
    @Autowired Clock clock;
    @Autowired TentativaCapturaPort tentativas;
    @Autowired ProcesarPagoExternoUseCase externo;
    @Autowired TransaccionPort transacciones;
    @Autowired ComprobantePort comprobantes;
    @Autowired PlatformTransactionManager txManager;
    @MockitoBean PasarelaPagoExternaPort pasarela;
    @MockitoSpyBean IngresoPort ingresos;
    @BeforeEach void datos(){
        jdbc.update("DELETE FROM tentativa_captura");jdbc.update("DELETE FROM tipo_cambio");
        MySqlLineaBaseDatos.reiniciar(jdbc,clock);MySqlLineaBaseDatos.comprobante(jdbc,clock);
        when(pasarela.nombreProveedor()).thenReturn("PROVEEDOR");when(pasarela.estaHabilitada()).thenReturn(true);
        doAnswer(i->{
            assertFalse(TransactionSynchronizationManager.isActualTransactionActive());assertEquals("PENDIENTE_CAPTURA",estado());
            assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM tentativa_captura WHERE comprobante_abierto=800",Integer.class));return aprobada("CAP-1");
        }).when(pasarela).capturarOrden(anyString());
    }
    ResultadoCaptura aprobada(String id){return new ResultadoCaptura(true,id,new BigDecimal("31.47"),"USD","COMPLETED");}
    TentativaCaptura tentativa(){return tentativas.findByOrden("PROVEEDOR","ORD-1").orElseThrow();}
    int contar(String tabla){return jdbc.queryForObject("SELECT COUNT(*) FROM "+tabla,Integer.class);}
    String estado(){return jdbc.queryForObject("SELECT estado FROM comprobante WHERE id_comprobante=800",String.class);}
    Pago capturar(){return externo.capturarPublico("fase0-codigo","ORD-1");}
    void provocarDesconocido(){doThrow(new IllegalStateException("timeout sintetico")).when(pasarela).capturarOrden("ORD-1");assertThrows(ReglaNegocioException.class,this::capturar);}
    @Test void aprobacionYReplayConservanUnaCapturaUnPagoYUnIngreso(){
        var p=capturar();var repetido=capturar();assertEquals(p.getIdPago(),repetido.getIdPago());
        assertEquals(1,contar("pago"));assertEquals(1,contar("ingreso"));assertEquals("PAGADO",estado());
        assertEquals(TentativaCaptura.Estado.CONSOLIDADA,tentativa().estado());verify(pasarela,times(1)).capturarOrden("ORD-1");
    }
    @Test void timeoutNoLiberaReservaNiCuentaRechazosNiRecaptura(){
        provocarDesconocido();assertEquals(TentativaCaptura.Estado.DESCONOCIDA,tentativa().estado());
        assertEquals("PENDIENTE_CAPTURA",estado());assertEquals(0,contar("pago"));assertEquals(0,contar("ingreso"));
        assertThrows(ReglaNegocioException.class,this::capturar);
        assertThrows(ReglaNegocioException.class,()->externo.capturarPublico("fase0-codigo","ORD-2"));
        verify(pasarela,times(1)).capturarOrden(anyString());assertEquals(1,contar("tentativa_captura"));
    }
    @ParameterizedTest @ValueSource(strings={"importe","moneda","identidad","escala"}) void respuestaIncompatibleQuedaEnRevision(String caso){
        var r=new ResultadoCaptura(true,caso.equals("identidad")?null:"CAP-1",caso.equals("importe")?BigDecimal.ONE:new BigDecimal(caso.equals("escala")?"31.471":"31.47"),caso.equals("moneda")?"EUR":"USD","COMPLETED");
        doReturn(r).when(pasarela).capturarOrden("ORD-1");assertThrows(ReglaNegocioException.class,this::capturar);
        assertEquals(TentativaCaptura.Estado.DESCONOCIDA,tentativa().estado());assertEquals("PENDIENTE_CAPTURA",estado());
        assertEquals(0,contar("pago"));assertEquals(0,contar("ingreso"));
        assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM auditoria_evento WHERE accion='CAPTURA_ESCALADA_GERENTE'",Integer.class));
    }
    @Test void rechazoFirmeConfirmaIntentoYPermiteOtraOrdenSinReutilizarLaAnterior(){
        doReturn(new ResultadoCaptura(false,"CAP-REJ",new BigDecimal("31.47"),"USD","DECLINED")).when(pasarela).capturarOrden("ORD-1");
        assertThrows(PagoRechazadoException.class,this::capturar);assertEquals(TentativaCaptura.Estado.RECHAZADA,tentativa().estado());
        assertEquals("EMITIDO",estado());assertEquals(1,contar("pago"));assertEquals(0,contar("ingreso"));
        assertThrows(PagoRechazadoException.class,this::capturar);verify(pasarela,times(1)).capturarOrden("ORD-1");
        externo.capturarPublico("fase0-codigo","ORD-2");assertEquals(2,contar("pago"));assertEquals(1,contar("ingreso"));assertEquals(2,contar("tentativa_captura"));
    }
    @Test void falloLocalConservaResultadoConfirmadoYSnapshotParaReintentarSinHttp(){
        doAnswer(i->{i.callRealMethod();throw new IllegalStateException("tras ingreso durable");}).when(ingresos).guardar(any());
        assertThrows(RuntimeException.class,this::capturar);assertEquals(TentativaCaptura.Estado.CONFIRMADA,tentativa().estado());
        assertEquals(0,contar("pago"));assertEquals(0,contar("ingreso"));assertEquals("PENDIENTE_CAPTURA",estado());
        doCallRealMethod().when(ingresos).guardar(any());
        jdbc.update("INSERT INTO tipo_cambio(moneda_origen,moneda_destino,valor,fecha_actualizacion) VALUES('USD','PEN',4.0000,CURRENT_TIMESTAMP)");
        var p=capturar();assertEquals(new BigDecimal("3.7500"),p.getTipoCambio());assertEquals(new BigDecimal("31.47"),p.getMontoCobro());
        assertEquals(1,contar("pago"));assertEquals(1,contar("ingreso"));verify(pasarela,times(1)).capturarOrden("ORD-1");
    }
    @Test void legacyNoPuedeRecapturarUnaTentativaDurable(){
        provocarDesconocido();var legacy=mock(ProcesarPagoExternoUseCase.class);
        var conmutada=new CapturaExternaConmutada(CapturaExternaConmutada.Modo.LEGACY,legacy,externo,tentativas,pasarela);
        assertThrows(ReglaNegocioException.class,()->conmutada.capturarPublico("fase0-codigo","ORD-1"));verifyNoInteractions(legacy);
    }
    @Test void suspensionImpideCrearOrdenYCapturar(){
        var legacy=mock(ProcesarPagoExternoUseCase.class);var durable=mock(ProcesarPagoExternoUseCase.class);
        var c=new CapturaExternaConmutada(CapturaExternaConmutada.Modo.SUSPENDIDA,legacy,durable,tentativas,pasarela);
        assertThrows(ReglaNegocioException.class,()->c.capturarPublico("fase0-codigo","ORD-1"));
        assertThrows(ReglaNegocioException.class,()->c.crearOrdenPublica("fase0-codigo","r","c"));verifyNoInteractions(legacy,durable);
    }
    @Test void httpSuspendeTxExteriorYLiberaLocksAntesDeConsolidar() throws Exception {
        var pool=Executors.newSingleThreadExecutor();
        doAnswer(i->{
            assertFalse(TransactionSynchronizationManager.isActualTransactionActive());
            pool.submit(()->transacciones.ejecutarNueva(()->comprobantes.findByIdParaActualizar(800).orElseThrow())).get(5,TimeUnit.SECONDS);
            return aprobada("CAP-1");
        }).when(pasarela).capturarOrden("ORD-1");
        try{
            new TransactionTemplate(txManager).executeWithoutResult(status->{capturar();assertTrue(TransactionSynchronizationManager.isActualTransactionActive());status.setRollbackOnly();});
            assertEquals(1,contar("pago"));assertEquals(1,contar("ingreso"));
        }finally{pool.shutdownNow();assertTrue(pool.awaitTermination(5,TimeUnit.SECONDS));}
    }
}
