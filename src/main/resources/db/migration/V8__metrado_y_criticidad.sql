ALTER TABLE partida ADD COLUMN critica BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE avance_partida
    ADD COLUMN metrado_ejecutado DECIMAL(14,4) NULL,
    ADD CONSTRAINT ck_avance_metrado CHECK (metrado_ejecutado IS NULL OR metrado_ejecutado >= 0);
-- Las entradas anteriores mantienen su porcentaje y no reciben un metrado inventado.
