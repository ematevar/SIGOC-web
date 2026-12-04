package com.sigoc.sigoc_web.infrastructure;
import com.sigoc.sigoc_web.SigocWebApplication;
import com.sigoc.sigoc_web.application.usecases.GestionarCobranza;
import com.sigoc.sigoc_web.domain.models.*;
import com.sigoc.sigoc_web.domain.ports.in.GestionarCompraUseCase;
import org.springframework.boot.*;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.core.io.FileSystemResource;
import org.testcontainers.containers.MySQLContainer;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
/** Se compila aparte y se ejecuta solo con las clases de produccion de la version anterior. */
public class CompatibilidadAnteriorProbe {
    static void exigir(boolean condicion,String razon){if(!condicion)throw new AssertionError(razon);}
    static ConfigurableApplicationContext abrir(MySQLContainer<?> db,String ddl){
        return new SpringApplicationBuilder(SigocWebApplication.class).web(WebApplicationType.NONE).run(
                "--spring.datasource.url="+db.getJdbcUrl(),"--spring.datasource.username="+db.getUsername(),
                "--spring.datasource.password="+db.getPassword(),"--spring.datasource.driver-class-name=com.mysql.cj.jdbc.Driver",
                "--spring.jpa.database-platform=org.hibernate.dialect.MySQLDialect","--spring.jpa.hibernate.ddl-auto="+ddl,
                "--spring.sql.init.mode=never","--spring.main.banner-mode=off","--logging.level.root=WARN");
    }
    public static void main(String[] args) throws Exception {
        System.setProperty("spring.devtools.restart.enabled","false");
        exigir(Arrays.stream(GestionarCobranza.class.getDeclaredMethods()).anyMatch(m->m.getName().equals("persistirPagoAprobado")),"No se cargo la clase de FASE-1.");
        try{Class.forName("com.sigoc.sigoc_web.application.usecases.ConsultaEnlacePagable");throw new AssertionError("Classpath contaminado con FASE-2.");}catch(ClassNotFoundException esperada){}
        int tablas;
        try(var db=new MySQLContainer<>("mysql:8.0.36").withDatabaseName("fase2_compat")){
            db.start();
            try(var contexto=abrir(db,"create")){
                var jdbc=new JdbcTemplate(contexto.getBean(javax.sql.DataSource.class));var clock=contexto.getBean(Clock.class);
                LocalDate fecha=LocalDate.now(clock).minusDays(2);
                jdbc.update("INSERT INTO obra(id_obra,nombre,cliente,ubicacion,presupuesto_total,fecha_inicio_plan,fecha_fin_plan,estado,activo) VALUES(100,'Compatibilidad','Cliente','Lima',1000,?,?,'En Ejecución',1)",fecha.minusMonths(1),fecha.plusMonths(1));
                jdbc.update("INSERT INTO proveedor(id_proveedor,razon_social,ruc,activo) VALUES(400,'Proveedor compat','20601234567',1)");
                jdbc.update("INSERT INTO material(id_material,nombre,unidad_medida,stock_actual,stock_minimo,costo_unitario_ref,activo) VALUES(300,'Material compat','u',100,10,5,1)");
                var nombres=jdbc.queryForList("SHOW TABLES",String.class);tablas=nombres.size();
                var ddl=new LinkedHashMap<String,String>();var filas=new LinkedHashMap<String,Long>();
                for(var tabla:nombres){ddl.put(tabla,jdbc.query("SHOW CREATE TABLE "+tabla,(r,n)->r.getString(2)).getFirst());filas.put(tabla,jdbc.queryForObject("SELECT COUNT(*) FROM "+tabla,Long.class));}
                try(var c=contexto.getBean(javax.sql.DataSource.class).getConnection()){
                    ScriptUtils.executeSqlScript(c,new FileSystemResource(args[0]));ScriptUtils.executeSqlScript(c,new FileSystemResource(args[0]));
                }
                for(var tabla:nombres){exigir(ddl.get(tabla).equals(jdbc.query("SHOW CREATE TABLE "+tabla,(r,n)->r.getString(2)).getFirst()),"DDL previo modificado: "+tabla);exigir(filas.get(tabla).equals(jdbc.queryForObject("SELECT COUNT(*) FROM "+tabla,Long.class)),"Datos previos modificados: "+tabla);}
                exigir(jdbc.queryForList("SHOW TABLES",String.class).size()==tablas+1,"La expansion no fue solo aditiva.");
            }
            try(var contexto=abrir(db,"validate")){
                var jdbc=new JdbcTemplate(contexto.getBean(javax.sql.DataSource.class));var fecha=LocalDate.now(contexto.getBean(Clock.class)).minusDays(2);
                var compra=contexto.getBean(GestionarCompraUseCase.class).registrar(new UsuarioSesion(3,"alm","Almacen",RolSistema.ALMACENERO,false),400,100,300,"Factura","COMPAT-1",fecha,new BigDecimal("2"),new BigDecimal("5"));
                exigir(compra.getIdCompra()!=null,"Compra anterior sin identidad.");
                exigir(jdbc.queryForObject("SELECT COUNT(*) FROM compra_material",Integer.class)==1,"Compra anterior no confirmada.");
                exigir(jdbc.queryForObject("SELECT COUNT(*) FROM egreso",Integer.class)==1,"Egreso anterior no confirmado.");
                exigir(jdbc.queryForObject("SELECT stock_actual FROM material WHERE id_material=300",BigDecimal.class).compareTo(new BigDecimal("102.00"))==0,"Stock anterior divergente.");
                exigir(jdbc.queryForObject("SELECT COUNT(*) FROM tentativa_captura",Integer.class)==0,"El binario anterior escribio tentativas.");
            }
        }
        System.out.println("COMPATIBILITY_RESULT={\"legacy_class_verified\":true,\"fase2_classes_absent\":true,\"old_tables\":"+tablas+",\"ddl_and_rows_unchanged\":true,\"migration_repeated\":true,\"old_restart_validate\":true,\"old_purchase_confirmed\":true,\"old_egreso_confirmed\":true,\"new_table_empty\":true}");
    }
}
