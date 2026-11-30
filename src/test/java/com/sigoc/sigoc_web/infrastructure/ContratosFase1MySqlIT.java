package com.sigoc.sigoc_web.infrastructure;
import com.sigoc.sigoc_web.contracts.CompraPortContrato;
import com.sigoc.sigoc_web.domain.ports.out.*;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import java.time.Clock;
@SpringBootTest
@Testcontainers(disabledWithoutDocker = true)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class ContratosFase1MySqlIT implements CompraPortContrato {
    @Container static final MySQLContainer<?> MYSQL=new MySQLContainer<>("mysql:8.0.36").withDatabaseName("fase1_contratos");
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
    @Autowired CompraPort compraPort;
    @BeforeEach void datos(){
        MySqlLineaBaseDatos.reiniciar(jdbc,clock);
        MySqlLineaBaseDatos.comprobante(jdbc,clock);
        jdbc.update("INSERT INTO material(id_material,nombre,unidad_medida,stock_actual,stock_minimo,costo_unitario_ref,activo) VALUES(301,'Segundo','u',100,10,5,1)");
    }
    public CompraPort compras(){return compraPort;}
    public int numeroDetalles(){return jdbc.queryForObject("SELECT COUNT(*) FROM detalle_compra",Integer.class);}
}
