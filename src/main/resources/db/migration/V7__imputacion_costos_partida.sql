ALTER TABLE partida ADD CONSTRAINT uq_partida_obra_identidad UNIQUE (id_partida, id_obra);
ALTER TABLE egreso
    ADD COLUMN id_partida INT NULL,
    ADD INDEX idx_egreso_partida_fecha (id_partida, fecha),
    ADD CONSTRAINT fk_egreso_partida_obra FOREIGN KEY (id_partida, id_obra)
        REFERENCES partida (id_partida, id_obra);
-- Los egresos históricos conservan id_partida NULL: nunca se distribuyen por peso.
