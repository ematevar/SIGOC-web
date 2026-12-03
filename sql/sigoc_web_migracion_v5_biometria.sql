-- Reconocimiento facial. Ejecutar conectado a la BD SIGOC, antes de desplegar esta version.
-- Aditiva y repetible: no elimina datos; las asistencias existentes quedan como MANUAL.
CREATE TABLE IF NOT EXISTS plantilla_facial (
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
    INDEX idx_plantilla_empleado_activo (id_empleado, activo)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

SET @sigoc_ddl := IF(
    (SELECT COUNT(*) FROM information_schema.columns
      WHERE table_schema = DATABASE() AND table_name = 'asistencia' AND column_name = 'metodo_entrada') = 0,
    'ALTER TABLE asistencia
        ADD COLUMN metodo_entrada VARCHAR(10) NOT NULL DEFAULT ''MANUAL'',
        ADD COLUMN metodo_salida VARCHAR(10) NULL,
        ADD COLUMN confianza_entrada DECIMAL(5,4) NULL,
        ADD COLUMN confianza_salida DECIMAL(5,4) NULL',
    'SELECT 1');
PREPARE sigoc_stmt FROM @sigoc_ddl;
EXECUTE sigoc_stmt;
DEALLOCATE PREPARE sigoc_stmt;

UPDATE asistencia SET metodo_salida = 'MANUAL' WHERE hora_salida IS NOT NULL AND metodo_salida IS NULL;
