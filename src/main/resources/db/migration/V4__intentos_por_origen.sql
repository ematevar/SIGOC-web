-- Los rechazos de un origen no bloquean a todos los portadores del enlace.
-- Los registros previos se conservan como INTERNO; no se inventa una IP histórica.
ALTER TABLE pago ADD COLUMN clave_origen VARCHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT 'INTERNO';
CREATE INDEX ix_pago_rechazos_origen ON pago(id_comprobante,clave_origen,estado,activo,fecha_pago);
