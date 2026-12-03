-- Expansion aditiva P14. Ejecutar conectado a la BD SIGOC elegida por el operador.
-- No cambia tablas existentes; no activar modo DURABLE hasta completar PR-2.07.
-- No hay DROP, backfill ni cambio automatico de reservas historicas.
CREATE TABLE IF NOT EXISTS tentativa_captura
(
    id_tentativa
    CHAR
(
    36
) CHARACTER SET ascii COLLATE ascii_bin NOT NULL PRIMARY KEY,
    id_comprobante INT NOT NULL,
    id_valorizacion INT NOT NULL,
    id_obra INT NOT NULL,
    serie_numero VARCHAR
(
    30
) NOT NULL,
    proveedor VARCHAR
(
    30
) NOT NULL,
    id_orden_externa VARCHAR
(
    80
) COLLATE utf8mb4_bin NOT NULL,
    total_pen DECIMAL
(
    12,
    2
) NOT NULL,
    monto_usd DECIMAL
(
    12,
    2
) NOT NULL,
    tipo_cambio DECIMAL
(
    8,
    4
) NOT NULL,
    estado VARCHAR
(
    24
) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    id_captura_externa VARCHAR
(
    80
) COLLATE utf8mb4_bin NULL,
    monto_capturado DECIMAL
(
    18,
    6
) NULL,
    moneda VARCHAR
(
    3
) NULL,
    motivo VARCHAR
(
    250
) NULL,
    id_pago INT NULL,
    evidencia VARCHAR
(
    200
) NULL,
    huella_sha256 CHAR
(
    64
) CHARACTER SET ascii COLLATE ascii_bin NULL,
    id_operador INT NULL,
    creada DATETIME
(
    6
) NOT NULL,
    actualizada DATETIME
(
    6
) NOT NULL,
    comprobante_abierto INT GENERATED ALWAYS AS
(
    CASE
    WHEN
    estado
    IN
(
    'RESERVADA',
    'DESCONOCIDA',
    'CONFIRMADA',
    'RECHAZO_CONFIRMADO'
)
    THEN id_comprobante ELSE NULL END) STORED,
    CONSTRAINT uq_tentativa_orden UNIQUE
(
    proveedor,
    id_orden_externa
),
    CONSTRAINT uq_tentativa_captura UNIQUE
(
    proveedor,
    id_captura_externa
),
    CONSTRAINT uq_tentativa_abierta UNIQUE
(
    comprobante_abierto
),
    CONSTRAINT ck_tentativa_estado CHECK
(
    estado
    IN
(
    'RESERVADA',
    'DESCONOCIDA',
    'CONFIRMADA',
    'RECHAZO_CONFIRMADO',
    'CONSOLIDADA',
    'RECHAZADA'
)),
    CONSTRAINT ck_tentativa_importes CHECK
(
    total_pen >
    0
    AND
    monto_usd >
    0
    AND
    tipo_cambio >
    0
    AND
    version
    >=
    0
),
    INDEX ix_tentativa_pendiente
(
    estado,
    actualizada
)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE =utf8mb4_unicode_ci;
