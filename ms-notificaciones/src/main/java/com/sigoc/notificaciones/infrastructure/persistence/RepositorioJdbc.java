package com.sigoc.notificaciones.infrastructure.persistence;

import com.sigoc.notificaciones.application.port.RepositorioPort;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

/** Todas las consultas van parametrizadas. */
@Repository
public class RepositorioJdbc implements RepositorioPort {

    private final JdbcTemplate jdbc;

    public RepositorioJdbc(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void guardarToken(String sujeto, String hashToken, Instant expira) {
        int filas = jdbc.update("UPDATE vinculo SET token_hash=?, token_expira=? WHERE sujeto=?",
                hashToken, marca(expira), sujeto);
        if (filas == 0) {
            jdbc.update("INSERT INTO vinculo(sujeto, token_hash, token_expira) VALUES (?,?,?)",
                    sujeto, hashToken, marca(expira));
        }
    }

    @Override
    @Transactional
    public Optional<String> consumirToken(String hashToken, long chatId, Instant ahora) {
        List<String> sujetos = jdbc.queryForList(
                "SELECT sujeto FROM vinculo WHERE token_hash=? AND token_expira>? FOR UPDATE",
                String.class, hashToken, marca(ahora));
        if (sujetos.size() != 1) {
            return Optional.empty();
        }
        String sujeto = sujetos.getFirst();
        // Un chat pertenece a una sola cuenta a la vez.
        jdbc.update("UPDATE vinculo SET chat_id=NULL WHERE chat_id=? AND sujeto<>?", chatId, sujeto);
        jdbc.update("UPDATE vinculo SET chat_id=?, token_hash=NULL, token_expira=NULL WHERE sujeto=?", chatId, sujeto);
        return Optional.of(sujeto);
    }

    @Override
    public Optional<Long> chatDe(String sujeto) {
        return jdbc.queryForList("SELECT chat_id FROM vinculo WHERE sujeto=? AND chat_id IS NOT NULL",
                Long.class, sujeto).stream().findFirst();
    }

    @Override
    @Transactional
    public void eliminarVinculo(String sujeto) {
        jdbc.update("DELETE FROM vinculo WHERE sujeto=?", sujeto);
        jdbc.update("UPDATE envio SET estado='DESCARTADO' WHERE sujeto=? AND estado='PENDIENTE'", sujeto);
    }

    @Override
    public void eliminarChat(long chatId) {
        jdbc.update("DELETE FROM vinculo WHERE chat_id=?", chatId);
    }

    @Override
    public boolean encolar(String sujeto, String clave, String texto, Instant ahora) {
        try {
            jdbc.update("INSERT INTO envio(sujeto, clave, texto, estado, intentos, proximo_intento, creado) "
                    + "VALUES (?,?,?,'PENDIENTE',0,?,?)", sujeto, clave, texto, marca(ahora), marca(ahora));
            return true;
        } catch (DuplicateKeyException e) {
            return false;
        }
    }

    @Override
    public List<Envio> pendientes(Instant ahora, int maximo) {
        return jdbc.query("SELECT id, sujeto, texto, intentos FROM envio "
                        + "WHERE estado='PENDIENTE' AND proximo_intento<=? ORDER BY id LIMIT ?",
                (rs, n) -> new Envio(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getInt(4)),
                marca(ahora), maximo);
    }

    @Override
    public boolean reservarIntento(long id, int intentosEsperados, Instant ahora, Instant recuperarDesde) {
        return jdbc.update("UPDATE envio SET intentos=intentos+1,proximo_intento=? "
                        + "WHERE id=? AND estado='PENDIENTE' AND intentos=? AND intentos<5 AND proximo_intento<=?",
                marca(recuperarDesde), id, intentosEsperados, marca(ahora)) == 1;
    }

    @Override
    public void marcar(long id, String estado, int intentos, Instant proximoIntento) {
        jdbc.update("UPDATE envio SET estado=?, intentos=?, proximo_intento=? WHERE id=?",
                estado, intentos, marca(proximoIntento), id);
    }

    /** Se trunca: si la base redondeara hacia arriba, un envío recién encolado aún no estaría vencido. */
    private static Timestamp marca(Instant instante) {
        return Timestamp.from(instante.truncatedTo(ChronoUnit.MILLIS));
    }
}
