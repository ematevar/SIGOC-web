package com.sigoc.sigoc_web.read.reportes.infrastructure.adapters;

import com.sigoc.sigoc_web.modules.personal.api.EstadosAsistencia;
import com.sigoc.sigoc_web.read.reportes.domain.ports.out.DatosAnaliticaPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Date;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Consultas de solo lectura y parametrizadas para los reportes inteligentes. */
@Repository
@Transactional(readOnly = true)
public class AnaliticaJdbcAdapter implements DatosAnaliticaPort {

    private static final String SQL_OBRAS = """
            SELECT o.id_obra, o.nombre, o.ubicacion, o.fecha_inicio_plan, o.fecha_fin_plan,
              (SELECT COALESCE(SUM(p.peso_presupuestal * COALESCE((
                   SELECT a.porcentaje_avance FROM avance_partida a
                   WHERE a.id_partida=p.id_partida AND a.activo=1 AND a.fecha_reporte<=?
                   ORDER BY a.fecha_reporte DESC, a.id_avance DESC LIMIT 1), 0)) / 100.0, 0)
                 FROM partida p WHERE p.id_obra=o.id_obra AND p.activo=1) AS avance,
              (SELECT AVG(CASE WHEN UPPER(s.estado) IN (%s) THEN 1.0 ELSE 0.0 END) FROM asistencia s
                 WHERE s.id_obra=o.id_obra AND s.activo=1 AND s.fecha BETWEEN ? AND ?) AS asistencia,
              (SELECT COALESCE(SUM(p.peso_presupuestal * CASE WHEN p.fecha_inicio_plan IS NULL OR p.fecha_fin_plan IS NULL THEN 0
                  ELSE LEAST(1.0,GREATEST(0.0,(DATEDIFF(?,p.fecha_inicio_plan)+1.0)/(DATEDIFF(p.fecha_fin_plan,p.fecha_inicio_plan)+1.0))) END),0)
                 FROM partida p WHERE p.id_obra=o.id_obra AND p.activo=1) AS planificado,
              (SELECT COUNT(*)>0 AND SUM(p.peso_presupuestal)=100
                  AND SUM(p.fecha_inicio_plan IS NULL OR p.fecha_fin_plan IS NULL)=0
                 FROM partida p WHERE p.id_obra=o.id_obra AND p.activo=1) AS plan_completo
            FROM obra o
            WHERE o.activo=1 AND UPPER(o.estado) NOT IN ('FINALIZADA', 'INACTIVA', 'CERRADA')
            ORDER BY o.id_obra
            """;

    private static final String SQL_CONSUMO_STOCK = """
            SELECT m.id_material, m.nombre, m.unidad_medida, m.stock_actual, m.stock_minimo,
                   c.fecha_consumo, COALESCE(c.cantidad, 0)
            FROM material m
            LEFT JOIN consumo_material c ON c.id_material=m.id_material AND c.activo=1
                 AND c.fecha_consumo BETWEEN ? AND ?
            WHERE m.activo=1 ORDER BY m.nombre, m.id_material
            """;

    private static final String SQL_COMPRAS = """
            SELECT d.id_detalle, c.numero_comprobante, c.fecha_compra, m.id_material, m.nombre,
                   d.cantidad, d.precio_unitario
            FROM detalle_compra d
            JOIN compra_material c ON c.id_compra=d.id_compra
            JOIN material m ON m.id_material=d.id_material
            WHERE d.activo=1 AND c.activo=1 AND c.fecha_compra BETWEEN ? AND ?
            ORDER BY c.fecha_compra DESC, d.id_detalle DESC LIMIT 2000
            """;

    private static final String SQL_CONSUMOS = """
            SELECT c.id_consumo, c.fecha_consumo, m.id_material, m.nombre, c.cantidad, o.nombre
            FROM consumo_material c
            JOIN material m ON m.id_material=c.id_material
            JOIN partida p ON p.id_partida=c.id_partida
            JOIN obra o ON o.id_obra=p.id_obra
            WHERE c.activo=1 AND c.fecha_consumo BETWEEN ? AND ?
            ORDER BY c.fecha_consumo DESC, c.id_consumo DESC LIMIT 2000
            """;

    private static final String SQL_CAJA = """
            SELECT 1, fecha, monto FROM ingreso WHERE activo=1 AND fecha BETWEEN ? AND ?
            UNION ALL
            SELECT 0, fecha, monto FROM egreso WHERE activo=1 AND fecha BETWEEN ? AND ?
            """;

    private static final String SQL_PERSONAL = """
            SELECT e.id_empleado, e.nombres_apellidos, e.cargo,
              (SELECT COUNT(*) FROM asistencia a WHERE a.id_empleado=e.id_empleado AND a.activo=1
                 AND a.fecha BETWEEN ? AND ?) AS registros,
              (SELECT COUNT(*) FROM asistencia a WHERE a.id_empleado=e.id_empleado AND a.activo=1
                 AND a.fecha BETWEEN ? AND ? AND UPPER(a.estado) IN (%s)) AS asistencias
            FROM empleado e WHERE e.activo=1 ORDER BY e.id_empleado
            """;

    private static final String SQL_PRODUCCION_PERSONAL = """
            SELECT r.id_empleado, p.id_partida, p.nombre, p.unidad_medida,
                   SUM(r.cantidad_producida), COUNT(DISTINCT r.fecha)
            FROM produccion_empleado r
            JOIN empleado e ON e.id_empleado=r.id_empleado AND e.activo=1
            JOIN partida p ON p.id_partida=r.id_partida AND p.activo=1
            WHERE r.activo=1 AND r.fecha BETWEEN ? AND ?
            GROUP BY r.id_empleado, p.id_partida, p.nombre, p.unidad_medida
            ORDER BY p.id_partida, r.id_empleado
            """;

    private final JdbcTemplate jdbc;

    public AnaliticaJdbcAdapter(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static String marcadores() {
        return String.join(",", Collections.nCopies(EstadosAsistencia.validos().size(), "?"));
    }

    @Override
    public List<AvanceObra> obrasEnCurso(LocalDate hoy) {
        List<Object> parametros = new ArrayList<>();
        parametros.add(Date.valueOf(hoy));
        parametros.addAll(EstadosAsistencia.validos());
        parametros.add(Date.valueOf(hoy.minusDays(30)));
        parametros.add(Date.valueOf(hoy));
        parametros.add(Date.valueOf(hoy));
        return jdbc.query(SQL_OBRAS.formatted(marcadores()), (rs, n) -> {
            double asistencia = rs.getDouble(7);
            Double valor = rs.wasNull() ? null : asistencia;
            return new AvanceObra(rs.getInt(1), rs.getString(2), rs.getString(3), rs.getDate(4).toLocalDate(),
                    rs.getDate(5).toLocalDate(), rs.getDouble(6), valor, rs.getDouble(8), rs.getBoolean(9));
        }, parametros.toArray());
    }

    @Override
    public List<ConsumoStock> consumosPorMaterial(LocalDate desde, LocalDate hasta) {
        return jdbc.query(SQL_CONSUMO_STOCK, (rs, n) -> new ConsumoStock(rs.getInt(1), rs.getString(2),
                rs.getString(3), rs.getDouble(4), rs.getDouble(5),
                rs.getDate(6) == null ? null : rs.getDate(6).toLocalDate(), rs.getDouble(7)),
                Date.valueOf(desde), Date.valueOf(hasta));
    }

    @Override
    public List<Compra> compras(LocalDate desde, LocalDate hasta) {
        return jdbc.query(SQL_COMPRAS, (rs, n) -> new Compra(rs.getInt(1), rs.getString(2),
                rs.getDate(3).toLocalDate(), rs.getInt(4), rs.getString(5), rs.getDouble(6), rs.getDouble(7)),
                Date.valueOf(desde), Date.valueOf(hasta));
    }

    @Override
    public List<Consumo> consumos(LocalDate desde, LocalDate hasta) {
        return jdbc.query(SQL_CONSUMOS, (rs, n) -> new Consumo(rs.getInt(1), rs.getDate(2).toLocalDate(),
                rs.getInt(3), rs.getString(4), rs.getDouble(5), rs.getString(6)),
                Date.valueOf(desde), Date.valueOf(hasta));
    }

    @Override
    public List<Movimiento> movimientosCaja(LocalDate desde, LocalDate hasta) {
        return jdbc.query(SQL_CAJA, (rs, n) -> new Movimiento(rs.getInt(1) == 1, rs.getDate(2).toLocalDate(),
                rs.getDouble(3)), Date.valueOf(desde), Date.valueOf(hasta), Date.valueOf(desde), Date.valueOf(hasta));
    }

    @Override
    public List<Persona> personal(LocalDate desde, LocalDate hasta) {
        Date d = Date.valueOf(desde);
        Date h = Date.valueOf(hasta);
        List<Object> parametros = new ArrayList<>(List.of(d, h, d, h));
        parametros.addAll(EstadosAsistencia.validos());
        return jdbc.query(SQL_PERSONAL.formatted(marcadores()), (rs, n) -> new Persona(rs.getInt(1),
                rs.getString(2), rs.getString(3), rs.getInt(4), rs.getInt(5)),
                parametros.toArray());
    }

    @Override
    public List<ProduccionPersona> produccionPersonal(LocalDate desde, LocalDate hasta) {
        return jdbc.query(SQL_PRODUCCION_PERSONAL, (rs, n) -> new ProduccionPersona(rs.getInt(1),
                rs.getInt(2), rs.getString(3), rs.getString(4), rs.getDouble(5), rs.getInt(6)),
                Date.valueOf(desde), Date.valueOf(hasta));
    }
}
