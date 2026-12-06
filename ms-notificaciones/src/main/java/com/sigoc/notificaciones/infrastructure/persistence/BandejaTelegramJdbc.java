package com.sigoc.notificaciones.infrastructure.persistence;

import com.sigoc.notificaciones.application.port.BandejaTelegramPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public class BandejaTelegramJdbc implements BandejaTelegramPort {
    private final JdbcTemplate jdbc;
    private final Clock reloj;

    public BandejaTelegramJdbc(JdbcTemplate jdbc, Clock reloj) {
        this.jdbc = jdbc;
        this.reloj = reloj;
    }

    @Override
    public long siguiente() {
        return jdbc.queryForObject("SELECT siguiente FROM telegram_cursor WHERE id=1", Long.class);
    }

    @Override
    @Transactional
    public void guardar(List<Mensaje> mensajes) {
        long cursor = jdbc.queryForObject("SELECT siguiente FROM telegram_cursor WHERE id=1 FOR UPDATE", Long.class);
        long siguiente = cursor;
        Timestamp ahora = Timestamp.from(reloj.instant().truncatedTo(java.time.temporal.ChronoUnit.MILLIS));
        for (Mensaje mensaje : mensajes) {
            if (mensaje.id() < cursor) continue;
            // La PK y el cursor impiden duplicar una reentrega del proveedor.
            jdbc.update("INSERT INTO telegram_entrada(id,chat_id,comando,token_hash,estado,proximo_intento,creado) "
                            + "VALUES (?,?,?,?,'PENDIENTE',?,?)", mensaje.id(), mensaje.chatId(),
                    mensaje.comando().name(), mensaje.tokenHash(), ahora, ahora);
            siguiente = Math.max(siguiente, Math.addExact(mensaje.id(), 1));
        }
        jdbc.update("UPDATE telegram_cursor SET siguiente=? WHERE id=1", siguiente);
    }

    @Override
    public Optional<Pendiente> primero() {
        return jdbc.query("SELECT id,chat_id,comando,token_hash,estado,proximo_intento FROM telegram_entrada "
                        + "WHERE estado<>'PROCESADO' ORDER BY id LIMIT 1 FOR UPDATE",
                (rs, n) -> new Pendiente(new Mensaje(rs.getLong(1), rs.getLong(2),
                        Comando.valueOf(rs.getString(3)), rs.getString(4)),
                        "FALLIDO".equals(rs.getString(5)), rs.getTimestamp(6).toInstant()))
                .stream().findFirst();
    }

    @Override
    public void completar(long id) {
        jdbc.update("UPDATE telegram_entrada SET estado='PROCESADO',token_hash=NULL,resuelto=? WHERE id=?",
                Timestamp.from(reloj.instant()), id);
    }

    @Override
    @Transactional
    public void registrarFallo(long id, String tipoError, Instant ahora) {
        Integer intentos = jdbc.queryForObject("SELECT intentos FROM telegram_entrada "
                + "WHERE id=? AND estado='PENDIENTE' FOR UPDATE", Integer.class, id);
        int siguiente = intentos + 1;
        jdbc.update("UPDATE telegram_entrada SET intentos=?,estado=?,proximo_intento=?,ultimo_error=? WHERE id=?",
                siguiente, siguiente >= 5 ? "FALLIDO" : "PENDIENTE",
                Timestamp.from(ahora.plusSeconds(5L << Math.min(siguiente - 1, 4))), tipoError, id);
    }
}
