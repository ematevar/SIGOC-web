package com.sigoc.sigoc_web.infrastructure;
import com.sigoc.sigoc_web.shared.kernel.exceptions.ReglaNegocioException;
import com.sigoc.sigoc_web.modules.cobranza.domain.models.TentativaCaptura;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.TentativaCapturaPort;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.core.io.FileSystemResource;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.*;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
@SpringBootTest
@Testcontainers(disabledWithoutDocker = true)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class AlmacenTentativaMySqlIT {
    @Container static final MySQLContainer<?> MYSQL=new MySQLContainer<>("mysql:8.0.36").withDatabaseName("fase2_almacen");
    @DynamicPropertySource static void base(DynamicPropertyRegistry r){
        r.add("spring.datasource.url",MYSQL::getJdbcUrl);
        r.add("spring.datasource.username",MYSQL::getUsername);
        r.add("spring.datasource.password",MYSQL::getPassword);
        r.add("spring.datasource.driver-class-name",()->"com.mysql.cj.jdbc.Driver");
        r.add("spring.jpa.database-platform",()->"org.hibernate.dialect.MySQLDialect");
        r.add("spring.jpa.hibernate.ddl-auto",()->"create-drop");
    }
    @Autowired JdbcTemplate jdbc;
    @Autowired TentativaCapturaPort almacen;
    @Autowired PlatformTransactionManager txManager;
    @Autowired Clock clock;
    private void migrar() throws Exception {
        try(var c=Objects.requireNonNull(jdbc.getDataSource()).getConnection()){
            ScriptUtils.executeSqlScript(c,new FileSystemResource("sql/sigoc_web_migracion_v4_captura.sql"));
        }
    }
    @BeforeEach void datos() throws Exception {
        migrar();jdbc.update("DELETE FROM tentativa_captura");
        MySqlLineaBaseDatos.reiniciar(jdbc,clock);MySqlLineaBaseDatos.comprobante(jdbc,clock);
    }
    private TentativaCaptura reserva(int comprobante,String orden){
        return TentativaCaptura.reservar(comprobante,700,100,"CV01-800","PROVEEDOR",orden,new BigDecimal("118.00"),new BigDecimal("31.47"),new BigDecimal("3.7500"),LocalDateTime.now(clock));
    }
    private void insertar(TentativaCaptura t){new TransactionTemplate(txManager).executeWithoutResult(s->almacen.insertar(t));}
    @Test void migracionEsAditivaRepetibleYConservaEsquemaYDatosPrevios() throws Exception {
        jdbc.execute("DROP TABLE tentativa_captura"); // Exclusivamente esta BD efimera de prueba.
        var tablas=jdbc.queryForList("SHOW TABLES",String.class);var ddl=new LinkedHashMap<String,String>();var filas=new LinkedHashMap<String,Long>();
        for(String tabla:tablas){ddl.put(tabla,jdbc.query("SHOW CREATE TABLE "+tabla,(r,n)->r.getString(2)).getFirst());filas.put(tabla,jdbc.queryForObject("SELECT COUNT(*) FROM "+tabla,Long.class));}
        assertFalse(almacen.disponible());migrar();migrar();almacen.verificarEsquema();
        for(String tabla:tablas){assertEquals(ddl.get(tabla),jdbc.query("SHOW CREATE TABLE "+tabla,(r,n)->r.getString(2)).getFirst());assertEquals(filas.get(tabla),jdbc.queryForObject("SELECT COUNT(*) FROM "+tabla,Long.class));}
        assertEquals(tablas.size()+1,jdbc.queryForList("SHOW TABLES",String.class).size());
    }
    @Test void reservaSeLeeDesdeOtraTransaccionConSnapshotInalterado(){
        var t=reserva(800,"ORD-1");insertar(t);
        var leida=new TransactionTemplate(txManager).execute(s->almacen.findById(t.id()).orElseThrow());
        assertEquals(t.id(),leida.id());assertEquals(0,leida.version());assertEquals(t.totalPen(),leida.totalPen());assertEquals(t.tipoCambio(),leida.tipoCambio());
        assertEquals(t.id(),almacen.findByOrden("PROVEEDOR","ORD-1").orElseThrow().id());
    }
    @Test void falloExteriorRevierteReserva(){
        var t=reserva(800,"ROLLBACK");assertThrows(IllegalStateException.class,()->new TransactionTemplate(txManager).executeWithoutResult(s->{almacen.insertar(t);throw new IllegalStateException("rollback");}));
        assertTrue(almacen.findById(t.id()).isEmpty());
    }
    @ParameterizedTest @ValueSource(strings={"orden","abierta","captura"}) void identidadesUnicasImpidenDuplicados(String caso){
        var t=reserva(800,"ORD-1");insertar(t);
        var otra=reserva(caso.equals("abierta")?800:801,caso.equals("orden")?"ORD-1":"ORD-2");
        if(caso.equals("captura")){
            insertar(otra);
            var a=t.observada(TentativaCaptura.Estado.CONFIRMADA,"CAP-1",new BigDecimal("31.47"),"USD","OK",null,null,null,LocalDateTime.now(clock));
            new TransactionTemplate(txManager).executeWithoutResult(s->almacen.actualizar(a,0));
            var b=otra.observada(TentativaCaptura.Estado.CONFIRMADA,"CAP-1",new BigDecimal("31.47"),"USD","OK",null,null,null,LocalDateTime.now(clock));
            assertThrows(org.springframework.dao.DataIntegrityViolationException.class,()->new TransactionTemplate(txManager).executeWithoutResult(s->almacen.actualizar(b,0)));
        }else assertThrows(org.springframework.dao.DataIntegrityViolationException.class,()->insertar(otra));
    }
    @Test void versionObsoletaNoSobrescribeResultado(){
        var t=reserva(800,"CAS");insertar(t);
        var observado=t.observada(TentativaCaptura.Estado.DESCONOCIDA,null,null,null,"timeout",null,null,null,LocalDateTime.now(clock));
        new TransactionTemplate(txManager).executeWithoutResult(s->almacen.actualizar(observado,0));
        assertThrows(com.sigoc.sigoc_web.shared.kernel.exceptions.ReglaNegocioException.class,()->new TransactionTemplate(txManager).executeWithoutResult(s->almacen.actualizar(observado,0)));
        assertEquals(1,almacen.findById(t.id()).orElseThrow().version());
    }
    @Test void escrituraYLockRequierenTransaccion(){
        assertThrows(RuntimeException.class,()->almacen.insertar(reserva(800,"SIN-TX")));
        assertThrows(RuntimeException.class,()->almacen.findByIdParaActualizar("ausente"));
        assertTrue(almacen.pendientes().isEmpty());
    }
    @Test void esquemaSinIndiceDeIdentidadNoPermiteActivacion(){
        jdbc.execute("ALTER TABLE tentativa_captura DROP INDEX uq_tentativa_orden");
        try{
            Throwable error=assertThrows(RuntimeException.class,()->almacen.verificarEsquema());
            while(error.getCause()!=null)error=error.getCause();
            assertEquals("Indice de identidad incompatible: uq_tentativa_orden.",error.getMessage());
        }finally{jdbc.execute("ALTER TABLE tentativa_captura ADD CONSTRAINT uq_tentativa_orden UNIQUE(proveedor,id_orden_externa)");}
        almacen.verificarEsquema();
    }
}
