CREATE TABLE autorizacion_consumo (
    id_autorizacion BIGINT AUTO_INCREMENT PRIMARY KEY,
    id_partida INT NOT NULL,
    id_material INT NOT NULL,
    limite_total DECIMAL(12,2) NOT NULL,
    valido_hasta DATE NOT NULL,
    motivo VARCHAR(500) NOT NULL,
    id_usuario INT NOT NULL,
    creada DATETIME NOT NULL,
    CONSTRAINT ck_autorizacion_limite CHECK (limite_total > 0),
    CONSTRAINT fk_autorizacion_partida FOREIGN KEY (id_partida) REFERENCES partida(id_partida),
    CONSTRAINT fk_autorizacion_material FOREIGN KEY (id_material) REFERENCES material(id_material),
    CONSTRAINT fk_autorizacion_usuario FOREIGN KEY (id_usuario) REFERENCES usuario(id_usuario),
    INDEX idx_autorizacion_vigencia (id_partida,id_material,valido_hasta)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
