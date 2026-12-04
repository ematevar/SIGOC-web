-- Biometría de asistencia. Aplicada exclusivamente por Flyway.
-- Aditiva: no elimina datos; las asistencias existentes quedan como MANUAL.
CREATE TABLE plantilla_facial (
    id_plantilla INT AUTO_INCREMENT PRIMARY KEY,
    id_empleado INT NOT NULL,
    embedding_cifrado VARBINARY(1024) NULL, -- NULL al revocar: el vector se elimina
    modelo VARCHAR(40) NOT NULL,
    calidad DECIMAL(5,4) NOT NULL,
    fecha_consentimiento DATETIME NOT NULL,
    activo TINYINT(1) NOT NULL DEFAULT 1,
    fecha_borrado DATETIME NULL,
    id_usuario_registro INT NULL,
    fecha_registro DATETIME NULL,
    CONSTRAINT fk_plantilla_empleado FOREIGN KEY (id_empleado) REFERENCES empleado(id_empleado),
    empleado_activo INT GENERATED ALWAYS AS (CASE WHEN activo = 1 THEN id_empleado ELSE NULL END) STORED,
    UNIQUE KEY uq_plantilla_empleado_activo (empleado_activo),
    CONSTRAINT ck_plantilla_estado CHECK ((activo=1 AND fecha_borrado IS NULL AND embedding_cifrado IS NOT NULL) OR (activo=0 AND fecha_borrado IS NOT NULL AND embedding_cifrado IS NULL)),
    INDEX idx_plantilla_empleado_activo (id_empleado, activo)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

ALTER TABLE asistencia
    ADD COLUMN metodo_entrada VARCHAR(10) NOT NULL DEFAULT 'MANUAL',
    ADD COLUMN metodo_salida VARCHAR(10) NULL,
    ADD COLUMN confianza_entrada DECIMAL(5,4) NULL,
    ADD COLUMN confianza_salida DECIMAL(5,4) NULL;
UPDATE asistencia SET metodo_salida = 'MANUAL' WHERE hora_salida IS NOT NULL;
