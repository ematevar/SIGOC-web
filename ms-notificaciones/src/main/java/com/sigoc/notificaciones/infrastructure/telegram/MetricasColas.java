package com.sigoc.notificaciones.infrastructure.telegram;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.binder.MeterBinder;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;

/** Solo cantidades y tiempos; nunca chats, sujetos, tokens ni texto como etiquetas. */
@Component
public class MetricasColas implements MeterBinder {
    private final JdbcTemplate jdbc;
    private final Clock reloj;

    public MetricasColas(JdbcTemplate jdbc, Clock reloj) {
        this.jdbc = jdbc;
        this.reloj = reloj;
    }

    @Override
    public void bindTo(MeterRegistry registro) {
        for (String estado : new String[]{"PENDIENTE", "ENVIADO", "FALLIDO", "DESCARTADO"}) {
            Gauge.builder("sigoc.notificaciones.envios", this, m -> m.envios(estado))
                    .tag("estado", estado).register(registro);
        }
        Gauge.builder("sigoc.notificaciones.entrada.antiguedad", this, MetricasColas::antiguedad)
                .baseUnit("seconds").register(registro);
        Gauge.builder("sigoc.notificaciones.entrada.fallidos", this, MetricasColas::entradasFallidas).register(registro);
    }

    private double envios(String estado) {
        try {
            return jdbc.queryForObject("SELECT COUNT(*) FROM envio WHERE estado=?", Long.class, estado);
        } catch (DataAccessException e) { return Double.NaN; }
    }

    public double entradasFallidas() {
        try {
            return jdbc.queryForObject("SELECT COUNT(*) FROM telegram_entrada WHERE estado='FALLIDO'", Long.class);
        } catch (DataAccessException e) { return Double.NaN; }
    }

    public double antiguedad() {
        try {
            Timestamp primera = jdbc.queryForObject(
                    "SELECT MIN(creado) FROM telegram_entrada WHERE estado<>'PROCESADO'", Timestamp.class);
            return primera == null ? 0 : Math.max(0, Duration.between(primera.toInstant(), reloj.instant()).toSeconds());
        } catch (DataAccessException e) { return Double.NaN; }
    }
}
