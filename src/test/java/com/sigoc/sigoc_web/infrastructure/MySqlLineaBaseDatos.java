package com.sigoc.sigoc_web.infrastructure;

import org.springframework.jdbc.core.JdbcTemplate;
import java.time.*;

/** Datos sinteticos aislados de FASE-0; solo bases efimeras de Testcontainers. */
final class MySqlLineaBaseDatos {
    private MySqlLineaBaseDatos() {}

    static void reiniciar(JdbcTemplate jdbc, Clock clock) {
        for (String tabla : new String[]{"autorizacion_consumo", "auditoria_evento", "plantilla_facial", "tentativa_captura", "ingreso", "pago", "comprobante", "valorizacion", "egreso",
                "cierre_planilla", "produccion_empleado", "asistencia", "consumo_material", "partida_material",
                "avance_partida", "detalle_compra", "compra_material", "partida", "material", "proveedor", "empleado", "obra"}) {
            jdbc.update("DELETE FROM " + tabla);
        }
        String[] perfiles={"ADMIN","RESIDENTE","ALMACENERO","CONTADOR","GERENTE"};
        for(int i=0;i<perfiles.length;i++) {
            int id=i+1;
            jdbc.update("INSERT INTO usuario(id_usuario,nombre_completo,usuario_login,contrasena_hash,id_rol,estado,activo) SELECT ?,?,?, 'HASH_SINTETICO_NO_UTILIZABLE',(SELECT id_rol FROM rol WHERE nombre_rol=?),1,1 WHERE NOT EXISTS(SELECT 1 FROM usuario WHERE id_usuario=?)",id,"Usuario pruebas "+id,"fixture-usuario-"+id,perfiles[i],id);
        }
        LocalDate fecha = LocalDate.now(clock).minusDays(2);
        jdbc.update("""
                INSERT INTO obra(id_obra,nombre,cliente,ubicacion,presupuesto_total,fecha_inicio_plan,fecha_fin_plan,estado,activo)
                VALUES(100,'Obra F0','Cliente F0','Lima',1000,?,?, 'En Ejecución',1)
                """, fecha.minusMonths(1), fecha.plusMonths(1));
        jdbc.update("INSERT INTO partida(id_partida,id_obra,nombre,unidad_medida,metrado_planificado,peso_presupuestal,activo) VALUES(200,100,'Partida F0','m2',100,100,1)");
        jdbc.update("INSERT INTO material(id_material,nombre,unidad_medida,stock_actual,stock_minimo,costo_unitario_ref,activo) VALUES(300,'Material F0','u',100,10,5,1)");
        jdbc.update("INSERT INTO proveedor(id_proveedor,razon_social,ruc,activo) VALUES(400,'Proveedor F0','20601234567',1)");
        for (int id : new int[]{500, 501}) {
            jdbc.update("INSERT INTO empleado(id_empleado,nombres_apellidos,dni,cargo,jornal_diario,fecha_ingreso,activo) VALUES(?, ?, ?, 'Operario',100,?,1)",
                    id, "Empleado " + id, String.format("%08d", id), fecha.minusMonths(2));
            jdbc.update("INSERT INTO asistencia(id_empleado,id_obra,fecha,estado,activo) VALUES(?,100,?,'PRESENTE',1)", id, fecha);
        }
    }

    static void comprobante(JdbcTemplate jdbc, Clock clock) {
        LocalDate fecha = LocalDate.now(clock).minusDays(2);
        jdbc.update("""
                INSERT INTO valorizacion(id_valorizacion,id_obra,numero,periodo,periodo_inicio,periodo_fin,fecha_emision,
                avance_acumulado,porcentaje_avance_periodo,subtotal,igv,total,monto_valorizado,estado,activo)
                VALUES(700,100,1,'Periodo F0',?,?,?,10,10,100,18,118,118,'FACTURADA',1)
                """, fecha, fecha, fecha);
        jdbc.update("""
                INSERT INTO comprobante(id_comprobante,id_valorizacion,tipo_comprobante,serie,numero,serie_numero,
                fecha_emision,subtotal,igv,total,codigo_pago,vence_el,estado,activo)
                VALUES(800,700,'COMPROBANTE_VALORIZACION','CV01',800,'CV01-000800',?,100,18,118,'fase0-codigo',?,'EMITIDO',1)
                """, fecha, LocalDateTime.now(clock).plusHours(72));
    }
}
