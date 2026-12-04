package com.sigoc.sigoc_web.bootstrap.datos;

import org.flywaydb.core.Flyway;
import org.springframework.jdbc.datasource.AbstractDataSource;
import javax.sql.DataSource;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.sql.*;
import java.util.*;

/** Transición por BD sombra: nunca ejecuta DDL/DML en la fuente ni cambia DB_URL. */
public final class TransicionBaseDatos {
    private TransicionBaseDatos() {}
    private static final List<String> ORDEN = List.of("rol", "usuario", "cliente", "obra", "partida",
        "material", "proveedor", "empleado", "partida_material", "avance_partida", "compra_material",
        "detalle_compra", "consumo_material", "asistencia", "produccion_empleado", "cierre_planilla", "egreso",
        "valorizacion", "comprobante", "pago", "ingreso", "tipo_cambio", "auditoria_evento",
        "intento_login", "tentativa_captura");

    public static void main(String[] args) throws Exception {
        if (args.length != 2) throw new IllegalArgumentException("Indica BD fuente y BD sombra vacia distintas");
        var filas = transicionar(requerida("SIGOC_TRANSICION_JDBC_URL"), requerida("SIGOC_TRANSICION_USER"),
            requerida("SIGOC_TRANSICION_PASSWORD"), args[0], args[1]);
        System.out.println("TRANSICION_VALIDADA=" + filas + "; comprobar arranque JPA validate antes de conmutar DB_URL");
    }
    private static String requerida(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) throw new IllegalArgumentException("Falta variable " + name);
        return value;
    }
    private static String id(String value) {
        if (value == null || !value.matches("[A-Za-z][A-Za-z0-9_]{0,63}"))
            throw new IllegalArgumentException("Identificador de BD no permitido");
        return "`" + value + "`";
    }
    private static DataSource fuente(String url, String user, String password, String db) {
        id(db);
        return new AbstractDataSource() {
            @Override public Connection getConnection() throws SQLException { return getConnection(user, password); }
            @Override public Connection getConnection(String u, String p) throws SQLException {
                Connection c = DriverManager.getConnection(url, u, p);
                try { c.setCatalog(db); return c; } catch (SQLException ex) { c.close(); throw ex; }
            }
        };
    }
    private static Set<String> tablas(Connection c, String db) throws SQLException {
        var result = new TreeSet<String>();
        try (var p = c.prepareStatement("SELECT TABLE_NAME FROM information_schema.TABLES WHERE TABLE_SCHEMA=? AND TABLE_TYPE='BASE TABLE'")) {
            p.setString(1, db);
            try (var rs = p.executeQuery()) { while (rs.next()) result.add(rs.getString(1)); }
        }
        return result;
    }
    private static List<String> columnas(Connection c, String db, String table) throws SQLException {
        var result = new ArrayList<String>();
        try (var p = c.prepareStatement("SELECT COLUMN_NAME FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=? AND TABLE_NAME=? ORDER BY ORDINAL_POSITION")) {
            p.setString(1, db); p.setString(2, table);
            try (var rs = p.executeQuery()) { while (rs.next()) result.add(rs.getString(1)); }
        }
        return result;
    }
    public static Map<String, Long> transicionar(String url, String user, String password,
                                                String source, String target) throws Exception {
        id(source); id(target);
        if (source.equalsIgnoreCase(target)) throw new IllegalArgumentException("Fuente y destino deben ser distintos");
        DataSource ds = fuente(url, user, password, target);
        var expected = new Properties();
        try (var in = TransicionBaseDatos.class.getResourceAsStream("/db/columnas-legacy-v1.properties")) {
            if (in == null) throw new IllegalStateException("Falta contrato del esquema legacy");
            expected.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
        Set<String> existentes;
        try (var c = ds.getConnection()) {
            if (!tablas(c, target).isEmpty()) throw new IllegalStateException("La BD sombra debe existir y estar vacia");
            existentes = tablas(c, source);
            var requeridas = new TreeSet<>(expected.stringPropertyNames()); requeridas.remove("tentativa_captura");
            var permitidas = new TreeSet<>(expected.stringPropertyNames());
            if (!existentes.containsAll(requeridas) || !permitidas.containsAll(existentes))
                throw new IllegalStateException("Fuente no soportada: requiere baseline legacy completo de 24/25 tablas, sin historial Flyway");
            for (String table : existentes) {
                if (!new TreeSet<>(columnas(c, source, table)).equals(new TreeSet<>(List.of(expected.getProperty(table).split(",")))))
                    throw new IllegalStateException("Columnas legacy distintas en " + table + "; reconciliar sin tocar la fuente");
            }
        }
        // Todo DDL afecta exclusivamente a la sombra. Un fallo jamás modifica la fuente.
        Flyway.configure().dataSource(ds).locations("classpath:db/migration").target("1").cleanDisabled(true).load().migrate();
        var filas = new LinkedHashMap<String, Long>();
        try (var c = ds.getConnection()) {
            c.setTransactionIsolation(Connection.TRANSACTION_REPEATABLE_READ);
            c.setAutoCommit(false);
            try {
                for (String table : ORDEN) {
                    if (!existentes.contains(table)) continue;
                    List<String> cols = new ArrayList<>();
                    try (var p = c.prepareStatement("SELECT COLUMN_NAME FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=? AND TABLE_NAME=? AND GENERATION_EXPRESSION='' ORDER BY ORDINAL_POSITION")) {
                        p.setString(1,target); p.setString(2,table);
                        try (var rs=p.executeQuery()) { while(rs.next()) cols.add(rs.getString(1)); }
                    }
                    String names = String.join(",", cols.stream().map(TransicionBaseDatos::id).toList());
                    String values = String.join(",", cols.stream().map(x -> table.equals("pago") && x.equals("id_ingreso_generado") ? "NULL" : id(x)).toList());
                    try (var s = c.createStatement()) {
                        s.executeUpdate("INSERT INTO " + id(target) + "." + id(table) + " (" + names + ") SELECT " + values + " FROM " + id(source) + "." + id(table));
                        try (var rs = s.executeQuery("SELECT COUNT(*) FROM " + id(source) + "." + id(table))) { rs.next(); filas.put(table, rs.getLong(1)); }
                        try (var rs = s.executeQuery("SELECT COUNT(*) FROM " + id(target) + "." + id(table))) {
                            rs.next(); if (rs.getLong(1) != filas.get(table)) throw new IllegalStateException("Conteo distinto en " + table);
                        }
                    }
                }
                try (var s = c.createStatement()) {
                    s.executeUpdate("UPDATE " + id(target) + ".pago p JOIN " + id(source) + ".pago original ON original.id_pago=p.id_pago SET p.id_ingreso_generado=original.id_ingreso_generado");
                }
                c.commit();
            } catch (Exception ex) { c.rollback(); throw ex; }
        }
        // Nuevas restricciones se aplican tras copiar. Si fallan, descartar/reconciliar la sombra.
        // El operador conserva la fuente y no debe conmutar hasta terminar validate y los controles.
        Flyway.configure().dataSource(ds).locations("classpath:db/migration").cleanDisabled(true).load().migrate();
        return Collections.unmodifiableMap(filas);
    }
}
