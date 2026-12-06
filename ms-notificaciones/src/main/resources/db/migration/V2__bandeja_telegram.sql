CREATE TABLE telegram_cursor (
    id INT PRIMARY KEY CHECK (id = 1),
    siguiente BIGINT NOT NULL
);
INSERT INTO telegram_cursor(id, siguiente) VALUES (1, 0);

CREATE TABLE telegram_entrada (
    id BIGINT PRIMARY KEY,
    chat_id BIGINT NOT NULL,
    comando VARCHAR(16) NOT NULL,
    token_hash CHAR(64),
    estado VARCHAR(12) NOT NULL,
    intentos INT NOT NULL DEFAULT 0,
    proximo_intento TIMESTAMP NOT NULL,
    ultimo_error VARCHAR(120),
    creado TIMESTAMP NOT NULL,
    resuelto TIMESTAMP
);
CREATE INDEX ix_telegram_entrada_estado ON telegram_entrada(estado, id);
