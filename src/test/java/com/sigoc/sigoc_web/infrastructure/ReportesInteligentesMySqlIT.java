package com.sigoc.sigoc_web.infrastructure;

import com.sigoc.sigoc_web.read.reportes.domain.ports.out.DatosAnaliticaPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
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
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

/** Las consultas de los reportes inteligentes contra MySQL real. */
@SpringBootTest
@Testcontainers
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class ReportesInteligentesMySqlIT {

    @Container
    static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.0.36").withDatabaseName("inteligentes");

    @DynamicPropertySource
    static void base(DynamicPropertyRegistry r) {
        MySqlPropiedadesPrueba.registrar(r, MYSQL);
    }

    @Autowired JdbcTemplate jdbc;
    @Autowired DatosAnaliticaPort datos;
    @Autowired Clock reloj;

    private LocalDate fecha;

    @BeforeEach
    void preparar() {
        MySqlLineaBaseDatos.reiniciar(jdbc, reloj);
        fecha = LocalDate.now(reloj).minusDays(2);
        jdbc.update("INSERT INTO avance_partida(id_partida,fecha_reporte,porcentaje_avance,id_usuario,activo) VALUES(200,?,40,2,1)", fecha);
        jdbc.update("INSERT INTO consumo_material(id_partida,id_material,fecha_consumo,cantidad,id_usuario,activo) VALUES(200,300,?,7,2,1)", fecha);
        jdbc.update("INSERT INTO compra_material(id_compra,id_proveedor,tipo_comprobante,fecha_compra,numero_comprobante,total,activo) VALUES(900,400,'Factura',?,'F1-1',50,1)", fecha);
        jdbc.update("INSERT INTO detalle_compra(id_compra,id_material,cantidad,precio_unitario,subtotal,activo) VALUES(900,300,10,5,50,1)");
        jdbc.update("INSERT INTO produccion_empleado(id_empleado,id_partida,fecha,cantidad_producida,activo) VALUES(500,200,?,12,1)", fecha);
        jdbc.update("INSERT INTO egreso(id_obra,fecha,tipo_egreso,concepto,monto,activo) VALUES(100,?,'OTRO','Prueba',30,1)", fecha);
        jdbc.update("INSERT INTO ingreso(id_obra,fecha,concepto,monto,activo) VALUES(100,?,'Prueba',90,1)", fecha);
    }

    @Test
    void leenAvanceStockComprasCajaYPersonal() {
        LocalDate hoy = LocalDate.now(reloj);
        LocalDate desde = hoy.minusDays(60);

        var obra = datos.obrasEnCurso(hoy).getFirst();
        assertEquals("Lima", obra.ubicacion());
        assertEquals(40.0, obra.avancePct(), 0.001);
        assertEquals(1.0, obra.asistencia(), 0.001);

        var stock = datos.consumosPorMaterial(desde, hoy).getFirst();
        assertEquals(7.0, stock.cantidad(), 0.001);
        assertEquals(fecha, stock.fecha());
        assertNull(datos.consumosPorMaterial(hoy, hoy).getFirst().fecha(), "material sin consumo en el rango");

        assertEquals("F1-1", datos.compras(desde, hoy).getFirst().comprobante());
        assertEquals("Obra F0", datos.consumos(desde, hoy).getFirst().obra());
        assertEquals(60.0, datos.movimientosCaja(desde, hoy).stream()
                .mapToDouble(m -> m.ingreso() ? m.monto() : -m.monto()).sum(), 0.001);

        var persona = datos.personal(desde, hoy).getFirst();
        assertEquals(1, persona.registros());
        assertEquals(1, persona.asistencias());
        var produccion = datos.produccionPersonal(desde, hoy).getFirst();
        assertEquals(500, produccion.idEmpleado());
        assertEquals(200, produccion.idPartida());
        assertEquals("m2", produccion.unidad());
        assertEquals(12.0, produccion.cantidad(), 0.001);
        assertEquals(1, produccion.dias());
    }

    @Test
    void produccionSeparaPartidasYUnidadesSinMultiplicarAsistencias() {
        jdbc.update("INSERT INTO partida(id_partida,id_obra,nombre,unidad_medida,metrado_planificado,peso_presupuestal,activo) "
                + "VALUES(201,100,'Concreto','m3',100,10,1),(202,100,'Otra partida','m2',100,10,1)");
        jdbc.update("INSERT INTO produccion_empleado(id_empleado,id_partida,fecha,cantidad_producida,activo) "
                + "VALUES(500,200,?,8,1),(500,200,?,10,1),(500,201,?,3,1),(500,202,?,7,1)",
                fecha, fecha.minusDays(1), fecha, fecha);
        jdbc.update("INSERT INTO produccion_empleado(id_empleado,id_partida,fecha,cantidad_producida,activo,fecha_borrado) "
                + "VALUES(500,201,?,900,0,NOW())", fecha);
        jdbc.update("INSERT INTO produccion_empleado(id_empleado,id_partida,fecha,cantidad_producida,activo) "
                + "VALUES(500,201,?,999,1)", fecha.minusDays(100));
        LocalDate hoy = LocalDate.now(reloj);

        var produccion = datos.produccionPersonal(hoy.minusDays(60), hoy);

        assertEquals(3, produccion.size());
        assertEquals(30.0, produccion.get(0).cantidad()); // 12 + 8 + 10, solo partida 200.
        assertEquals(2, produccion.get(0).dias()); // Dos registros del mismo día cuentan un solo día.
        assertEquals("m3", produccion.get(1).unidad());
        assertEquals(3.0, produccion.get(1).cantidad());
        assertEquals(7.0, produccion.get(2).cantidad()); // Misma unidad, distinta partida: no se suma.
        assertEquals(1, datos.personal(hoy.minusDays(60), hoy).getFirst().registros());

        jdbc.update("UPDATE partida SET activo=0,fecha_borrado=NOW() WHERE id_partida=201");
        assertEquals(2, datos.produccionPersonal(hoy.minusDays(60), hoy).size());
        jdbc.update("UPDATE empleado SET activo=0,fecha_borrado=NOW() WHERE id_empleado=500");
        assertTrue(datos.produccionPersonal(hoy.minusDays(60), hoy).isEmpty());
    }

    @Test
    void ignoranRegistrosAnulados() {
        // La base exige fecha de baja en todo registro anulado.
        jdbc.update("UPDATE compra_material SET activo=0, fecha_borrado=NOW()");
        jdbc.update("UPDATE obra SET estado='Finalizada'");
        LocalDate hoy = LocalDate.now(reloj);
        assertTrue(datos.compras(hoy.minusDays(60), hoy).isEmpty());
        assertTrue(datos.obrasEnCurso(hoy).isEmpty());
    }
}
