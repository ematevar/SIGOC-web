package com.sigoc.notificaciones.infrastructure.telegram;

import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/** Una entrada agotada bloquea el orden de comandos y requiere intervención visible. */
@Component
public class BandejaTelegramHealthIndicator implements HealthIndicator {
    private final JdbcTemplate jdbc;
    private final MetricasColas metricas;

    public BandejaTelegramHealthIndicator(JdbcTemplate jdbc, MetricasColas metricas) {
        this.jdbc = jdbc;
        this.metricas = metricas;
    }

    @Override
    public Health health() {
        try {
            Integer fallidos = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM telegram_entrada WHERE estado='FALLIDO'", Integer.class);
            double antiguedad = metricas.antiguedad();
            return (fallidos > 0 || !Double.isFinite(antiguedad) || antiguedad > 300 ? Health.down() : Health.up()).build();
        } catch (DataAccessException e) {
            return Health.down().build();
        }
    }
}
