package com.sigoc.sigoc_web.infrastructure;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Testcontainers
@DirtiesContext(classMode=DirtiesContext.ClassMode.AFTER_CLASS)
class InstalacionFlywayMySqlIT {
    @Container static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.0.36")
        .withDatabaseName("sigoc_db").withCommand("--character-set-server=utf8mb4", "--collation-server=utf8mb4_unicode_ci");
    @DynamicPropertySource static void base(DynamicPropertyRegistry r) { MySqlPropiedadesPrueba.registrar(r, MYSQL); }
    @Autowired JdbcTemplate jdbc;
    @Autowired Environment env;
    @Autowired Clock clock;

    private void cli(String sql) throws Exception {
        var result = MYSQL.execInContainer("env", "MYSQL_PWD=" + MYSQL.getPassword(), "mysql",
            "--user=" + MYSQL.getUsername(), "--database=" + MYSQL.getDatabaseName(), "--batch", "--execute=" + sql);
        assertEquals(0, result.getExitCode(), result.getStderr());
        System.out.println("[GATE-1 mysql CLI] exit=" + result.getExitCode() + " " + result.getStdout());
    }
    @Test void instalacionRealFlywayValidaJpaYCollations() {
        assertEquals("validate", env.getProperty("spring.jpa.hibernate.ddl-auto"));
        assertTrue(jdbc.queryForObject("SELECT COUNT(*) FROM flyway_schema_history WHERE success=1", Integer.class) >= 2);
        assertEquals(28, jdbc.queryForObject("SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME<>'flyway_schema_history'", Integer.class));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME<>'flyway_schema_history' AND TABLE_COLLATION<>'utf8mb4_unicode_ci'", Integer.class));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME<>'flyway_schema_history' AND CHARACTER_SET_NAME IS NOT NULL AND COLLATION_NAME NOT IN ('utf8mb4_unicode_ci','utf8mb4_bin','ascii_bin')", Integer.class));
        System.out.println("[GATE-1] Flyway aplicado; Hibernate validate; 27 tablas; collations verificadas");
    }
    @Test void cliYFixtureLimpianHistoriaCompletaSinHuerfanos() throws Exception {
        var hasher = new com.sigoc.sigoc_web.modules.identidad.infrastructure.adapters.Pbkdf2PasswordHasherAdapter();
        cli("SET @sigoc_admin_hash='" + hasher.hash(java.util.UUID.randomUUID().toString())
                + "'; SET @sigoc_gerente_hash='" + hasher.hash(java.util.UUID.randomUUID().toString())
                + "';\n" + Files.readString(Path.of("sql/fixtures/dev/usuarios_iniciales_demo.sql")));
        MySqlLineaBaseDatos.reiniciar(jdbc, clock);
        MySqlLineaBaseDatos.comprobante(jdbc, clock);
        jdbc.update("INSERT INTO pago(id_pago,id_obra,id_valorizacion,id_comprobante,monto,metodo_pago,codigo_operacion,fecha_pago,estado) VALUES(900,100,700,800,118,'EFECTIVO','GATE1',CURRENT_TIMESTAMP,'APROBADO')");
        jdbc.update("INSERT INTO ingreso(id_ingreso,id_obra,id_pago,fecha,concepto,monto) VALUES(901,100,900,CURRENT_DATE,'GATE1',118)");
        jdbc.update("INSERT INTO tentativa_captura(id_tentativa,id_comprobante,id_valorizacion,id_obra,serie_numero,proveedor,id_orden_externa,total_pen,monto_usd,tipo_cambio,estado,creada,actualizada) VALUES(UUID(),800,700,100,'CV01-800','GATE1','GATE1',118,31.47,3.75,'RESERVADA',NOW(),NOW())");
        assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM tentativa_captura",Integer.class));
        cli("SET @sigoc_fixture_autorizado=1;\n" + Files.readString(Path.of("sql/fixtures/dev/sigoc_datos_prueba.sql")));
        assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM tentativa_captura",Integer.class));
        assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM pago p LEFT JOIN obra o ON o.id_obra=p.id_obra WHERE o.id_obra IS NULL",Integer.class));
        assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM valorizacion v LEFT JOIN obra o ON o.id_obra=v.id_obra WHERE o.id_obra IS NULL",Integer.class));
        assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM comprobante c LEFT JOIN valorizacion v ON v.id_valorizacion=c.id_valorizacion WHERE v.id_valorizacion IS NULL",Integer.class));
        assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM ingreso i LEFT JOIN pago p ON p.id_pago=i.id_pago WHERE i.id_pago IS NOT NULL AND p.id_pago IS NULL",Integer.class));
        System.out.println("[GATE-1] Fixture CLI sobre historia previa: 0 huerfanos");
    }

    @Test void fixtureSinAutorizacionNoBorraDatos() throws Exception {
        int antes=jdbc.queryForObject("SELECT COUNT(*) FROM obra",Integer.class);
        var result=MYSQL.execInContainer("env","MYSQL_PWD="+MYSQL.getPassword(),"mysql","--user="+MYSQL.getUsername(),"--database=sigoc_db","--execute="+Files.readString(Path.of("sql/fixtures/dev/sigoc_datos_prueba.sql")));
        assertNotEquals(0,result.getExitCode());
        assertEquals(antes,jdbc.queryForObject("SELECT COUNT(*) FROM obra",Integer.class));
        System.out.println("[GATE-1 mysql CLI] fixture sin autorizacion rechazado; datos intactos");
    }
    @Test void transicionCopiaLegacySinModificarFuenteYValidaDestino() throws Exception {
        var prepared=MYSQL.execInContainer("env","MYSQL_PWD="+MYSQL.getPassword(),"mysql","--user=root","--execute="+
            "CREATE DATABASE sigoc_legacy; CREATE DATABASE sigoc_sombra; USE sigoc_legacy;\n"+
            Files.readString(Path.of("src/main/resources/db/migration/V1__baseline_modular.sql"))+
            "INSERT INTO obra(id_obra,nombre,cliente,presupuesto_total,fecha_inicio_plan,fecha_fin_plan) VALUES(777,'Preservar','Historico',100,'2026-01-01','2026-12-31'); ALTER TABLE obra CONVERT TO CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;");
        assertEquals(0,prepared.getExitCode(),prepared.getStderr());
        var copia=com.sigoc.sigoc_web.bootstrap.datos.TransicionBaseDatos.transicionar(MYSQL.getJdbcUrl(),"root",MYSQL.getPassword(),"sigoc_legacy","sigoc_sombra");
        assertEquals(1L,copia.get("obra"));
        var admin=new JdbcTemplate(new org.springframework.jdbc.datasource.DriverManagerDataSource(MYSQL.getJdbcUrl(),"root",MYSQL.getPassword()));
        assertEquals(1,admin.queryForObject("SELECT COUNT(*) FROM sigoc_legacy.obra WHERE id_obra=777 AND cliente='Historico'",Integer.class));
        assertEquals(0,admin.queryForObject("SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA='sigoc_legacy' AND TABLE_NAME='flyway_schema_history'",Integer.class));
        assertEquals("utf8mb4_general_ci",admin.queryForObject("SELECT TABLE_COLLATION FROM information_schema.TABLES WHERE TABLE_SCHEMA='sigoc_legacy' AND TABLE_NAME='obra'",String.class));
        try(var app=new org.springframework.boot.builder.SpringApplicationBuilder(com.sigoc.sigoc_web.SigocWebApplication.class)
            .web(org.springframework.boot.WebApplicationType.NONE).run("--spring.flyway.url="+MYSQL.getJdbcUrl().replace("/sigoc_db","/sigoc_sombra"),"--spring.flyway.user=root","--spring.flyway.password="+MYSQL.getPassword(),"--spring.datasource.url="+MYSQL.getJdbcUrl().replace("/sigoc_db","/sigoc_sombra"),"--spring.datasource.username=root","--spring.datasource.password="+MYSQL.getPassword(),"--spring.jpa.hibernate.ddl-auto=validate")) {
            var destino=new JdbcTemplate(app.getBean(javax.sql.DataSource.class));
            assertEquals(1,destino.queryForObject("SELECT COUNT(*) FROM obra WHERE id_obra=777",Integer.class));
        }
        assertThrows(IllegalStateException.class,()->com.sigoc.sigoc_web.bootstrap.datos.TransicionBaseDatos.transicionar(MYSQL.getJdbcUrl(),"root",MYSQL.getPassword(),"sigoc_legacy","sigoc_sombra"));
        System.out.println("[GATE-1] Transicion sombra + JPA validate; fuente intacta y destino no vacio rechazado");
    }
}
