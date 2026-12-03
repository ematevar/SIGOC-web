-- Preflight antes de cualquier ALTER persistente. Rechaza datos incompatibles; no los repara a ciegas.

CREATE TEMPORARY TABLE sigoc_preflight_integridad (regla VARCHAR(80) NOT NULL, errores BIGINT NOT NULL, CONSTRAINT ck_preflight_sin_anomalias CHECK (errores=0));

INSERT INTO sigoc_preflight_integridad SELECT 'asistencia_duplicada', n FROM (SELECT COUNT(*) AS n FROM (SELECT id_empleado,id_obra,fecha FROM asistencia WHERE activo=1 GROUP BY id_empleado,id_obra,fecha HAVING COUNT(*)>1) t) diagnostico;

INSERT INTO sigoc_preflight_integridad SELECT 'egreso_compra_duplicada', n FROM (SELECT COUNT(*) AS n FROM (SELECT id_compra FROM egreso WHERE activo=1 AND id_compra IS NOT NULL GROUP BY id_compra HAVING COUNT(*)>1) t) diagnostico;

INSERT INTO sigoc_preflight_integridad SELECT 'egreso_origen', n FROM (SELECT COUNT(*) AS n FROM egreso WHERE NOT ((id_compra IS NOT NULL AND id_cierre IS NULL AND tipo_egreso='Material') OR (id_compra IS NULL AND id_cierre IS NOT NULL AND tipo_egreso='Planilla') OR (id_compra IS NULL AND id_cierre IS NULL AND tipo_egreso='Otro'))) diagnostico;

INSERT INTO sigoc_preflight_integridad SELECT 'pago_referencias', n FROM (SELECT COUNT(*) AS n FROM pago p LEFT JOIN comprobante c ON c.id_comprobante=p.id_comprobante LEFT JOIN valorizacion v ON v.id_valorizacion=p.id_valorizacion WHERE (p.id_comprobante IS NULL)<>(p.id_valorizacion IS NULL) OR (p.id_comprobante IS NOT NULL AND (c.id_comprobante IS NULL OR v.id_valorizacion IS NULL OR c.id_valorizacion<>p.id_valorizacion OR v.id_obra<>p.id_obra))) diagnostico;

INSERT INTO sigoc_preflight_integridad SELECT 'subtotal_desfasado', n FROM (SELECT COUNT(*) AS n FROM detalle_compra WHERE subtotal<>ROUND(cantidad*precio_unitario,2)) diagnostico;

INSERT INTO sigoc_preflight_integridad SELECT 'vinculo_ingreso', n FROM (SELECT COUNT(*) AS n FROM ingreso i LEFT JOIN pago p ON p.id_pago=i.id_pago WHERE i.id_pago IS NOT NULL AND (p.id_pago IS NULL OR p.id_obra<>i.id_obra OR p.monto<>i.monto OR (p.id_ingreso_generado IS NOT NULL AND p.id_ingreso_generado<>i.id_ingreso))) diagnostico;

INSERT INTO sigoc_preflight_integridad SELECT 'vinculo_pago', n FROM (SELECT COUNT(*) AS n FROM pago p LEFT JOIN ingreso i ON i.id_ingreso=p.id_ingreso_generado WHERE p.id_ingreso_generado IS NOT NULL AND (i.id_ingreso IS NULL OR i.id_obra<>p.id_obra OR i.monto<>p.monto OR (i.id_pago IS NOT NULL AND i.id_pago<>p.id_pago))) diagnostico;

INSERT INTO sigoc_preflight_integridad SELECT 'ingreso_compartido', n FROM (SELECT COUNT(*) AS n FROM (SELECT id_ingreso_generado FROM pago WHERE id_ingreso_generado IS NOT NULL GROUP BY id_ingreso_generado HAVING COUNT(*)>1) t) diagnostico;

INSERT INTO sigoc_preflight_integridad SELECT 'baja_rol', n FROM (SELECT COUNT(*) AS n FROM rol WHERE NOT ((activo=1 AND fecha_borrado IS NULL) OR (activo=0 AND fecha_borrado IS NOT NULL))) diagnostico;

INSERT INTO sigoc_preflight_integridad SELECT 'baja_usuario', n FROM (SELECT COUNT(*) AS n FROM usuario WHERE NOT ((activo=1 AND fecha_borrado IS NULL) OR (activo=0 AND fecha_borrado IS NOT NULL))) diagnostico;

INSERT INTO sigoc_preflight_integridad SELECT 'baja_obra', n FROM (SELECT COUNT(*) AS n FROM obra WHERE NOT ((activo=1 AND fecha_borrado IS NULL) OR (activo=0 AND fecha_borrado IS NOT NULL))) diagnostico;

INSERT INTO sigoc_preflight_integridad SELECT 'baja_partida', n FROM (SELECT COUNT(*) AS n FROM partida WHERE NOT ((activo=1 AND fecha_borrado IS NULL) OR (activo=0 AND fecha_borrado IS NOT NULL))) diagnostico;

INSERT INTO sigoc_preflight_integridad SELECT 'baja_avance_partida', n FROM (SELECT COUNT(*) AS n FROM avance_partida WHERE NOT ((activo=1 AND fecha_borrado IS NULL) OR (activo=0 AND fecha_borrado IS NOT NULL))) diagnostico;

INSERT INTO sigoc_preflight_integridad SELECT 'baja_material', n FROM (SELECT COUNT(*) AS n FROM material WHERE NOT ((activo=1 AND fecha_borrado IS NULL) OR (activo=0 AND fecha_borrado IS NOT NULL))) diagnostico;

INSERT INTO sigoc_preflight_integridad SELECT 'baja_partida_material', n FROM (SELECT COUNT(*) AS n FROM partida_material WHERE NOT ((activo=1 AND fecha_borrado IS NULL) OR (activo=0 AND fecha_borrado IS NOT NULL))) diagnostico;

INSERT INTO sigoc_preflight_integridad SELECT 'baja_proveedor', n FROM (SELECT COUNT(*) AS n FROM proveedor WHERE NOT ((activo=1 AND fecha_borrado IS NULL) OR (activo=0 AND fecha_borrado IS NOT NULL))) diagnostico;

INSERT INTO sigoc_preflight_integridad SELECT 'baja_compra_material', n FROM (SELECT COUNT(*) AS n FROM compra_material WHERE NOT ((activo=1 AND fecha_borrado IS NULL) OR (activo=0 AND fecha_borrado IS NOT NULL))) diagnostico;

INSERT INTO sigoc_preflight_integridad SELECT 'baja_detalle_compra', n FROM (SELECT COUNT(*) AS n FROM detalle_compra WHERE NOT ((activo=1 AND fecha_borrado IS NULL) OR (activo=0 AND fecha_borrado IS NOT NULL))) diagnostico;

INSERT INTO sigoc_preflight_integridad SELECT 'baja_consumo_material', n FROM (SELECT COUNT(*) AS n FROM consumo_material WHERE NOT ((activo=1 AND fecha_borrado IS NULL) OR (activo=0 AND fecha_borrado IS NOT NULL))) diagnostico;

INSERT INTO sigoc_preflight_integridad SELECT 'baja_empleado', n FROM (SELECT COUNT(*) AS n FROM empleado WHERE NOT ((activo=1 AND fecha_borrado IS NULL) OR (activo=0 AND fecha_borrado IS NOT NULL))) diagnostico;

INSERT INTO sigoc_preflight_integridad SELECT 'baja_asistencia', n FROM (SELECT COUNT(*) AS n FROM asistencia WHERE NOT ((activo=1 AND fecha_borrado IS NULL) OR (activo=0 AND fecha_borrado IS NOT NULL))) diagnostico;

INSERT INTO sigoc_preflight_integridad SELECT 'baja_produccion_empleado', n FROM (SELECT COUNT(*) AS n FROM produccion_empleado WHERE NOT ((activo=1 AND fecha_borrado IS NULL) OR (activo=0 AND fecha_borrado IS NOT NULL))) diagnostico;

INSERT INTO sigoc_preflight_integridad SELECT 'baja_cierre_planilla', n FROM (SELECT COUNT(*) AS n FROM cierre_planilla WHERE NOT ((activo=1 AND fecha_borrado IS NULL) OR (activo=0 AND fecha_borrado IS NOT NULL))) diagnostico;

INSERT INTO sigoc_preflight_integridad SELECT 'baja_ingreso', n FROM (SELECT COUNT(*) AS n FROM ingreso WHERE NOT ((activo=1 AND fecha_borrado IS NULL) OR (activo=0 AND fecha_borrado IS NOT NULL))) diagnostico;

INSERT INTO sigoc_preflight_integridad SELECT 'baja_egreso', n FROM (SELECT COUNT(*) AS n FROM egreso WHERE NOT ((activo=1 AND fecha_borrado IS NULL) OR (activo=0 AND fecha_borrado IS NOT NULL))) diagnostico;

INSERT INTO sigoc_preflight_integridad SELECT 'baja_cliente', n FROM (SELECT COUNT(*) AS n FROM cliente WHERE NOT ((activo=1 AND fecha_borrado IS NULL) OR (activo=0 AND fecha_borrado IS NOT NULL))) diagnostico;

INSERT INTO sigoc_preflight_integridad SELECT 'baja_valorizacion', n FROM (SELECT COUNT(*) AS n FROM valorizacion WHERE NOT ((activo=1 AND fecha_borrado IS NULL) OR (activo=0 AND fecha_borrado IS NOT NULL))) diagnostico;

INSERT INTO sigoc_preflight_integridad SELECT 'baja_comprobante', n FROM (SELECT COUNT(*) AS n FROM comprobante WHERE NOT ((activo=1 AND fecha_borrado IS NULL) OR (activo=0 AND fecha_borrado IS NOT NULL))) diagnostico;

INSERT INTO sigoc_preflight_integridad SELECT 'baja_pago', n FROM (SELECT COUNT(*) AS n FROM pago WHERE NOT ((activo=1 AND fecha_borrado IS NULL) OR (activo=0 AND fecha_borrado IS NOT NULL))) diagnostico;

DROP TEMPORARY TABLE sigoc_preflight_integridad;

-- ingreso.id_pago es la fuente canonica; recuperar referencias legacy univocas antes de retirar el espejo.
UPDATE ingreso i JOIN pago p ON p.id_ingreso_generado=i.id_ingreso SET i.id_pago=p.id_pago WHERE i.id_pago IS NULL;
ALTER TABLE pago DROP FOREIGN KEY fk_pago_ingreso, DROP FOREIGN KEY fk_pago_valorizacion, DROP FOREIGN KEY fk_pago_comprobante, DROP COLUMN id_ingreso_generado;
ALTER TABLE ingreso DROP FOREIGN KEY fk_ingreso_pago;
ALTER TABLE valorizacion ADD CONSTRAINT uq_valorizacion_obra UNIQUE(id_valorizacion,id_obra);
ALTER TABLE comprobante ADD CONSTRAINT uq_comprobante_valor_ref UNIQUE(id_comprobante,id_valorizacion);
ALTER TABLE pago
  ADD CONSTRAINT ck_pago_referencia CHECK ((id_comprobante IS NULL AND id_valorizacion IS NULL) OR (id_comprobante IS NOT NULL AND id_valorizacion IS NOT NULL)),
  ADD CONSTRAINT fk_pago_comprobante_valor FOREIGN KEY(id_comprobante,id_valorizacion) REFERENCES comprobante(id_comprobante,id_valorizacion),
  ADD CONSTRAINT fk_pago_valor_obra FOREIGN KEY(id_valorizacion,id_obra) REFERENCES valorizacion(id_valorizacion,id_obra),
  ADD CONSTRAINT uq_pago_importe_obra UNIQUE(id_pago,id_obra,monto);
ALTER TABLE ingreso ADD CONSTRAINT fk_ingreso_pago_importe_obra FOREIGN KEY(id_pago,id_obra,monto) REFERENCES pago(id_pago,id_obra,monto);
ALTER TABLE asistencia
  ADD COLUMN empleado_activo INT GENERATED ALWAYS AS (CASE WHEN activo=1 THEN id_empleado ELSE NULL END) STORED,
  ADD CONSTRAINT uq_asistencia_activa UNIQUE(empleado_activo,id_obra,fecha);
ALTER TABLE egreso
  ADD COLUMN compra_activa INT GENERATED ALWAYS AS (CASE WHEN activo=1 THEN id_compra ELSE NULL END) STORED,
  ADD CONSTRAINT uq_egreso_compra_activa UNIQUE(compra_activa),
  ADD CONSTRAINT ck_egreso_origen CHECK (
    (id_compra IS NOT NULL AND id_cierre IS NULL AND tipo_egreso='Material') OR
    (id_compra IS NULL AND id_cierre IS NOT NULL AND tipo_egreso='Planilla') OR
    (id_compra IS NULL AND id_cierre IS NULL AND tipo_egreso='Otro'));
ALTER TABLE detalle_compra ADD CONSTRAINT ck_detalle_subtotal CHECK(subtotal=ROUND(cantidad*precio_unitario,2));

ALTER TABLE rol ADD CONSTRAINT ck_rol_baja CHECK ((activo=1 AND fecha_borrado IS NULL) OR (activo=0 AND fecha_borrado IS NOT NULL));

ALTER TABLE usuario ADD CONSTRAINT ck_usuario_baja CHECK ((activo=1 AND fecha_borrado IS NULL) OR (activo=0 AND fecha_borrado IS NOT NULL));

ALTER TABLE obra ADD CONSTRAINT ck_obra_baja CHECK ((activo=1 AND fecha_borrado IS NULL) OR (activo=0 AND fecha_borrado IS NOT NULL));

ALTER TABLE partida ADD CONSTRAINT ck_partida_baja CHECK ((activo=1 AND fecha_borrado IS NULL) OR (activo=0 AND fecha_borrado IS NOT NULL));

ALTER TABLE avance_partida ADD CONSTRAINT ck_avance_partida_baja CHECK ((activo=1 AND fecha_borrado IS NULL) OR (activo=0 AND fecha_borrado IS NOT NULL));

ALTER TABLE material ADD CONSTRAINT ck_material_baja CHECK ((activo=1 AND fecha_borrado IS NULL) OR (activo=0 AND fecha_borrado IS NOT NULL));

ALTER TABLE partida_material ADD CONSTRAINT ck_partida_material_baja CHECK ((activo=1 AND fecha_borrado IS NULL) OR (activo=0 AND fecha_borrado IS NOT NULL));

ALTER TABLE proveedor ADD CONSTRAINT ck_proveedor_baja CHECK ((activo=1 AND fecha_borrado IS NULL) OR (activo=0 AND fecha_borrado IS NOT NULL));

ALTER TABLE compra_material ADD CONSTRAINT ck_compra_material_baja CHECK ((activo=1 AND fecha_borrado IS NULL) OR (activo=0 AND fecha_borrado IS NOT NULL));

ALTER TABLE detalle_compra ADD CONSTRAINT ck_detalle_compra_baja CHECK ((activo=1 AND fecha_borrado IS NULL) OR (activo=0 AND fecha_borrado IS NOT NULL));

ALTER TABLE consumo_material ADD CONSTRAINT ck_consumo_material_baja CHECK ((activo=1 AND fecha_borrado IS NULL) OR (activo=0 AND fecha_borrado IS NOT NULL));

ALTER TABLE empleado ADD CONSTRAINT ck_empleado_baja CHECK ((activo=1 AND fecha_borrado IS NULL) OR (activo=0 AND fecha_borrado IS NOT NULL));

ALTER TABLE asistencia ADD CONSTRAINT ck_asistencia_baja CHECK ((activo=1 AND fecha_borrado IS NULL) OR (activo=0 AND fecha_borrado IS NOT NULL));

ALTER TABLE produccion_empleado ADD CONSTRAINT ck_produccion_empleado_baja CHECK ((activo=1 AND fecha_borrado IS NULL) OR (activo=0 AND fecha_borrado IS NOT NULL));

ALTER TABLE cierre_planilla ADD CONSTRAINT ck_cierre_planilla_baja CHECK ((activo=1 AND fecha_borrado IS NULL) OR (activo=0 AND fecha_borrado IS NOT NULL));

ALTER TABLE ingreso ADD CONSTRAINT ck_ingreso_baja CHECK ((activo=1 AND fecha_borrado IS NULL) OR (activo=0 AND fecha_borrado IS NOT NULL));

ALTER TABLE egreso ADD CONSTRAINT ck_egreso_baja CHECK ((activo=1 AND fecha_borrado IS NULL) OR (activo=0 AND fecha_borrado IS NOT NULL));

ALTER TABLE cliente ADD CONSTRAINT ck_cliente_baja CHECK ((activo=1 AND fecha_borrado IS NULL) OR (activo=0 AND fecha_borrado IS NOT NULL));

ALTER TABLE valorizacion ADD CONSTRAINT ck_valorizacion_baja CHECK ((activo=1 AND fecha_borrado IS NULL) OR (activo=0 AND fecha_borrado IS NOT NULL));

ALTER TABLE comprobante ADD CONSTRAINT ck_comprobante_baja CHECK ((activo=1 AND fecha_borrado IS NULL) OR (activo=0 AND fecha_borrado IS NOT NULL));

ALTER TABLE pago ADD CONSTRAINT ck_pago_baja CHECK ((activo=1 AND fecha_borrado IS NULL) OR (activo=0 AND fecha_borrado IS NOT NULL));
