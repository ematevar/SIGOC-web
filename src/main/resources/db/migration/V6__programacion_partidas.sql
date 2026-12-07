-- Sin fechas ficticias para partidas existentes. Ambas fechas o ninguna.
ALTER TABLE partida
    ADD COLUMN fecha_inicio_plan DATE NULL,
    ADD COLUMN fecha_fin_plan DATE NULL,
    ADD CONSTRAINT ck_partida_programacion CHECK (
        (fecha_inicio_plan IS NULL AND fecha_fin_plan IS NULL)
        OR (fecha_inicio_plan IS NOT NULL AND fecha_fin_plan IS NOT NULL
            AND fecha_fin_plan >= fecha_inicio_plan)
    );
