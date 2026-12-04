-- Baseline canonico previo al blindaje relacional. No incluir USE ni CREATE DATABASE.
-- La base destino debe estar vacia; Flyway registra esta version.
ALTER DATABASE CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

CREATE TABLE rol (
    id_rol INT AUTO_INCREMENT PRIMARY KEY,
    nombre_rol VARCHAR(40) NOT NULL UNIQUE,
    activo TINYINT (1) NOT NULL DEFAULT 1,
    fecha_borrado DATETIME NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE usuario (
    id_usuario INT AUTO_INCREMENT PRIMARY KEY,
    nombre_completo VARCHAR(120) NOT NULL,
    usuario_login VARCHAR(40) NOT NULL UNIQUE,
    contrasena_hash VARCHAR(255) NOT NULL,
    id_rol INT NOT NULL,
    estado INT NOT NULL DEFAULT 1,
    activo TINYINT (1) NOT NULL DEFAULT 1,
    fecha_borrado DATETIME NULL,
    id_usuario_registro INT NULL,
    fecha_registro DATETIME NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE obra (
    id_obra INT AUTO_INCREMENT PRIMARY KEY,
    nombre VARCHAR(150) NOT NULL,
    cliente VARCHAR(150) NOT NULL,
    ubicacion VARCHAR(200),
    presupuesto_total DECIMAL (12,2) NOT NULL,
    fecha_inicio_plan DATE NOT NULL,
    fecha_fin_plan DATE NOT NULL,
    estado VARCHAR(20) NOT NULL DEFAULT 'Planificada',
    activo TINYINT (1) NOT NULL DEFAULT 1,
    fecha_borrado DATETIME NULL,
    CONSTRAINT chk_obra_presupuesto CHECK ( presupuesto_total > 0 ),
    CONSTRAINT chk_obra_fechas CHECK ( fecha_fin_plan >= fecha_inicio_plan ),
    id_cliente INT NULL,
    id_usuario_registro INT NULL,
    fecha_registro DATETIME NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE partida (
    id_partida INT AUTO_INCREMENT PRIMARY KEY,
    id_obra INT NOT NULL,
    nombre VARCHAR(150) NOT NULL,
    unidad_medida VARCHAR(20) NOT NULL,
    metrado_planificado DECIMAL (10,2) NOT NULL,
    peso_presupuestal DECIMAL (5,2) NOT NULL,
    activo TINYINT (1) NOT NULL DEFAULT 1,
    fecha_borrado DATETIME NULL,
    CONSTRAINT chk_partida_metrado CHECK ( metrado_planificado > 0 ),
    CONSTRAINT chk_partida_peso CHECK ( peso_presupuestal > 0 AND peso_presupuestal <= 100 ),
    id_usuario_registro INT NULL,
    fecha_registro DATETIME NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE avance_partida (
    id_avance INT AUTO_INCREMENT PRIMARY KEY,
    id_partida INT NOT NULL,
    fecha_reporte DATE NOT NULL,
    porcentaje_avance DECIMAL (5,2) NOT NULL,
    observaciones VARCHAR(255),
    id_usuario INT NOT NULL,
    activo TINYINT (1) NOT NULL DEFAULT 1,
    fecha_borrado DATETIME NULL,
    CONSTRAINT chk_avance_porcentaje CHECK ( porcentaje_avance BETWEEN 0 AND 100 ),
    INDEX idx_avance_partida_fecha ( id_partida, fecha_reporte ),
    fecha_registro DATETIME NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE material (
    id_material INT AUTO_INCREMENT PRIMARY KEY,
    nombre VARCHAR(120) NOT NULL,
    unidad_medida VARCHAR(20) NOT NULL,
    stock_actual DECIMAL (10,2) NOT NULL DEFAULT 0,
    stock_minimo DECIMAL (10,2) NOT NULL DEFAULT 0,
    costo_unitario_ref DECIMAL (10,2) NOT NULL DEFAULT 0,
    activo TINYINT (1) NOT NULL DEFAULT 1,
    fecha_borrado DATETIME NULL,
    CONSTRAINT chk_material_stock CHECK ( stock_actual >= 0 AND stock_minimo >= 0 AND costo_unitario_ref >= 0 ),
    id_usuario_registro INT NULL,
    fecha_registro DATETIME NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE partida_material (
    id_partida_material INT AUTO_INCREMENT PRIMARY KEY,
    id_partida INT NOT NULL,
    id_material INT NOT NULL,
    cantidad_presupuestada DECIMAL (10,2) NOT NULL,
    activo TINYINT (1) NOT NULL DEFAULT 1,
    fecha_borrado DATETIME NULL,
    CONSTRAINT chk_pm_cantidad CHECK ( cantidad_presupuestada > 0 ),
    UNIQUE KEY uq_partida_material ( id_partida, id_material )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE proveedor (
    id_proveedor INT AUTO_INCREMENT PRIMARY KEY,
    razon_social VARCHAR(150) NOT NULL,
    ruc VARCHAR(11) NOT NULL UNIQUE,
    telefono VARCHAR(20),
    direccion VARCHAR(200),
    activo TINYINT (1) NOT NULL DEFAULT 1,
    fecha_borrado DATETIME NULL,
    id_usuario_registro INT NULL,
    fecha_registro DATETIME NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE compra_material (
    id_compra INT AUTO_INCREMENT PRIMARY KEY,
    id_proveedor INT NOT NULL,
    tipo_comprobante VARCHAR(20) NOT NULL DEFAULT 'Factura',
    fecha_compra DATE NOT NULL,
    numero_comprobante VARCHAR(30) NOT NULL,
    total DECIMAL (12,2) NOT NULL DEFAULT 0,
    activo TINYINT (1) NOT NULL DEFAULT 1,
    fecha_borrado DATETIME NULL,
    CONSTRAINT chk_compra_total CHECK ( total > 0 ),
    UNIQUE KEY uq_proveedor_comprobante ( id_proveedor, numero_comprobante ),
    id_usuario_registro INT NULL,
    fecha_registro DATETIME NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE detalle_compra (
    id_detalle INT AUTO_INCREMENT PRIMARY KEY,
    id_compra INT NOT NULL,
    id_material INT NOT NULL,
    cantidad DECIMAL (10,2) NOT NULL,
    precio_unitario DECIMAL (10,2) NOT NULL,
    subtotal DECIMAL (12,2) NOT NULL,
    activo TINYINT (1) NOT NULL DEFAULT 1,
    fecha_borrado DATETIME NULL,
    CONSTRAINT chk_detalle_valores CHECK ( cantidad > 0 AND precio_unitario > 0 AND subtotal > 0 )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE consumo_material (
    id_consumo INT AUTO_INCREMENT PRIMARY KEY,
    id_partida INT NOT NULL,
    id_material INT NOT NULL,
    fecha_consumo DATE NOT NULL,
    cantidad DECIMAL (10,2) NOT NULL,
    id_usuario INT NOT NULL,
    activo TINYINT (1) NOT NULL DEFAULT 1,
    fecha_borrado DATETIME NULL,
    CONSTRAINT chk_consumo_cantidad CHECK ( cantidad > 0 ),
    INDEX idx_consumo_material_fecha ( id_material, fecha_consumo ),
    fecha_registro DATETIME NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE empleado (
    id_empleado INT AUTO_INCREMENT PRIMARY KEY,
    nombres_apellidos VARCHAR(150) NOT NULL,
    dni VARCHAR(8) NOT NULL UNIQUE,
    cargo VARCHAR(60) NOT NULL,
    jornal_diario DECIMAL (8,2) NOT NULL,
    fecha_ingreso DATE NOT NULL,
    activo TINYINT (1) NOT NULL DEFAULT 1,
    fecha_borrado DATETIME NULL,
    CONSTRAINT chk_empleado_jornal CHECK ( jornal_diario > 0 ),
    id_usuario_registro INT NULL,
    fecha_registro DATETIME NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE asistencia (
    id_asistencia INT AUTO_INCREMENT PRIMARY KEY,
    id_empleado INT NOT NULL,
    id_obra INT NOT NULL,
    fecha DATE NOT NULL,
    hora_entrada TIME,
    hora_salida TIME,
    estado VARCHAR(15) NOT NULL,
    activo TINYINT (1) NOT NULL DEFAULT 1,
    fecha_borrado DATETIME NULL,
    INDEX idx_asistencia_obra_fecha ( id_obra, fecha ),
    id_usuario_registro INT NULL,
    fecha_registro DATETIME NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE produccion_empleado (
    id_produccion INT AUTO_INCREMENT PRIMARY KEY,
    id_empleado INT NOT NULL,
    id_partida INT NOT NULL,
    fecha DATE NOT NULL,
    cantidad_producida DECIMAL (10,2) NOT NULL,
    activo TINYINT (1) NOT NULL DEFAULT 1,
    fecha_borrado DATETIME NULL,
    CONSTRAINT chk_produccion_cantidad CHECK ( cantidad_producida > 0 ),
    id_usuario_registro INT NULL,
    fecha_registro DATETIME NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE cierre_planilla (
    id_cierre INT AUTO_INCREMENT PRIMARY KEY,
    id_obra INT NOT NULL,
    fecha_inicio_periodo DATE NOT NULL,
    fecha_fin_periodo DATE NOT NULL,
    fecha_cierre DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    monto_total DECIMAL (12,2) NOT NULL DEFAULT 0,
    id_usuario INT NOT NULL,
    activo TINYINT (1) NOT NULL DEFAULT 1,
    fecha_borrado DATETIME NULL,
    CONSTRAINT chk_cierre_fechas CHECK ( fecha_fin_periodo >= fecha_inicio_periodo )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE ingreso (
    id_ingreso INT AUTO_INCREMENT PRIMARY KEY,
    id_obra INT NOT NULL,
    fecha DATE NOT NULL,
    concepto VARCHAR(150) NOT NULL,
    monto DECIMAL (12,2) NOT NULL,
    activo TINYINT (1) NOT NULL DEFAULT 1,
    fecha_borrado DATETIME NULL,
    CONSTRAINT chk_ingreso_monto CHECK ( monto > 0 ),
    id_pago INT NULL,
    UNIQUE KEY uq_ingreso_pago (id_pago),
    id_usuario_registro INT NULL,
    fecha_registro DATETIME NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE egreso (
    id_egreso INT AUTO_INCREMENT PRIMARY KEY,
    id_obra INT NOT NULL,
    fecha DATE NOT NULL,
    tipo_egreso VARCHAR(20) NOT NULL,
    concepto VARCHAR(150) NOT NULL,
    monto DECIMAL (12,2) NOT NULL,
    id_compra INT NULL,
    id_cierre INT NULL,
    activo TINYINT (1) NOT NULL DEFAULT 1,
    fecha_borrado DATETIME NULL,
    CONSTRAINT chk_egreso_monto CHECK ( monto > 0 ),
    INDEX idx_egreso_obra_fecha ( id_obra, fecha ),
    id_usuario_registro INT NULL,
    fecha_registro DATETIME NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE cliente (
    id_cliente INT AUTO_INCREMENT PRIMARY KEY,
    tipo_documento VARCHAR(10) NOT NULL,
    numero_documento VARCHAR(11) NOT NULL UNIQUE,
    nombre_razon_social VARCHAR(150) NOT NULL,
    telefono VARCHAR(15) NOT NULL,
    correo VARCHAR(120) NULL,
    direccion VARCHAR(200) NULL,
    activo TINYINT (1) NOT NULL DEFAULT 1,
    fecha_borrado DATETIME NULL,
    id_usuario_registro INT NULL,
    fecha_registro DATETIME NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE valorizacion (
    id_valorizacion INT AUTO_INCREMENT PRIMARY KEY,
    id_obra INT NOT NULL,
    numero INT NOT NULL DEFAULT 1,
    periodo VARCHAR(30) NOT NULL,
    periodo_inicio DATE NULL,
    periodo_fin DATE NULL,
    fecha_emision DATE NOT NULL,
    porcentaje_avance_periodo DECIMAL (5,2) NOT NULL,
    avance_acumulado DECIMAL (5,2) NOT NULL DEFAULT 0,
    monto_valorizado DECIMAL (12,2) NOT NULL,
    subtotal DECIMAL (12,2) NOT NULL DEFAULT 0,
    igv DECIMAL (12,2) NOT NULL DEFAULT 0,
    total DECIMAL (12,2) NOT NULL DEFAULT 0,
    estado VARCHAR(25) NOT NULL DEFAULT 'EMITIDA',
    activo TINYINT (1) NOT NULL DEFAULT 1,
    fecha_borrado DATETIME NULL,
    id_usuario_registro INT NULL,
    fecha_registro DATETIME NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE comprobante (
    id_comprobante INT AUTO_INCREMENT PRIMARY KEY,
    id_valorizacion INT NOT NULL,
    tipo_comprobante VARCHAR(30) NOT NULL DEFAULT 'COMPROBANTE_INTERNO',
    serie VARCHAR(10) NOT NULL DEFAULT 'CV01',
    numero INT NOT NULL DEFAULT 1,
    serie_numero VARCHAR(25) NOT NULL UNIQUE,
    codigo_pago VARCHAR(64) NULL UNIQUE,
    vence_el DATETIME NULL,
    fecha_emision DATE NOT NULL,
    subtotal DECIMAL (12,2) NOT NULL,
    igv DECIMAL (12,2) NOT NULL,
    total DECIMAL (12,2) NOT NULL,
    estado VARCHAR(25) NOT NULL DEFAULT 'EMITIDO',
    activo TINYINT (1) NOT NULL DEFAULT 1,
    fecha_borrado DATETIME NULL,
    id_usuario_registro INT NULL,
    fecha_registro DATETIME NULL,
    UNIQUE KEY uq_comprobante_valorizacion ( id_valorizacion )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE pago (
    id_pago INT AUTO_INCREMENT PRIMARY KEY,
    id_obra INT NOT NULL,
    id_valorizacion INT NULL,
    id_comprobante INT NULL,
    id_ingreso_generado INT NULL,
    pasarela VARCHAR(30) NOT NULL DEFAULT 'PASARELA_SIMULADA',
    id_orden_externa VARCHAR(80) COLLATE utf8mb4_bin NULL,
    id_captura_externa VARCHAR(80) COLLATE utf8mb4_bin NULL UNIQUE,
    monto DECIMAL (12,2) NOT NULL,
    monto_cobro DECIMAL (12,2) NULL,
    moneda_cobro VARCHAR(3) NOT NULL DEFAULT 'PEN',
    tipo_cambio DECIMAL (8,4) NULL,
    metodo_pago VARCHAR(40) NOT NULL,
    marca_tarjeta VARCHAR(20) NULL,
    ultimos4 VARCHAR(4) NULL,
    codigo_operacion VARCHAR(50) NOT NULL UNIQUE,
    fecha_pago DATETIME NOT NULL,
    estado VARCHAR(25) NOT NULL DEFAULT 'PENDIENTE',
    motivo VARCHAR(255) NULL,
    activo TINYINT (1) NOT NULL DEFAULT 1,
    fecha_borrado DATETIME NULL,
    id_usuario_registro INT NULL,
    fecha_registro DATETIME NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE tipo_cambio (
    id_tipo_cambio INT AUTO_INCREMENT PRIMARY KEY,
    moneda_origen VARCHAR(3) NOT NULL,
    moneda_destino VARCHAR(3) NOT NULL,
    valor DECIMAL (8,4) NOT NULL,
    fecha_actualizacion DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    id_usuario_registro INT NULL,
    UNIQUE KEY uq_moneda_par ( moneda_origen, moneda_destino )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE auditoria_evento (
    id_evento BIGINT AUTO_INCREMENT PRIMARY KEY,
    fecha_hora DATETIME NOT NULL,
    id_usuario INT NULL,
    usuario_login VARCHAR(60) NULL,
    rol VARCHAR(40) NULL,
    accion VARCHAR(60) NOT NULL,
    entidad VARCHAR(60) NULL,
    id_entidad VARCHAR(60) NULL,
    resultado VARCHAR(20) NOT NULL,
    detalle VARCHAR(500) NULL,
    INDEX idx_auditoria_fecha ( fecha_hora ),
    INDEX idx_auditoria_accion ( accion ),
    INDEX idx_auditoria_usuario ( id_usuario )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE intento_login (
    clave_login VARCHAR(60) NOT NULL,
    fallos INT NOT NULL DEFAULT 0,
    bloqueado_hasta DATETIME NULL,
    actualizado_el DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY ( clave_login )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE tentativa_captura (
    id_tentativa CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL PRIMARY KEY,
    id_comprobante INT NOT NULL,
    id_valorizacion INT NOT NULL,
    id_obra INT NOT NULL,
    serie_numero VARCHAR(30) NOT NULL,
    proveedor VARCHAR(30) NOT NULL,
    id_orden_externa VARCHAR(80) COLLATE utf8mb4_bin NOT NULL,
    total_pen DECIMAL (12,2) NOT NULL,
    monto_usd DECIMAL (12,2) NOT NULL,
    tipo_cambio DECIMAL (8,4) NOT NULL,
    estado VARCHAR(24) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    id_captura_externa VARCHAR(80) COLLATE utf8mb4_bin NULL,
    monto_capturado DECIMAL (18,6) NULL,
    moneda VARCHAR(3) NULL,
    motivo VARCHAR(250) NULL,
    id_pago INT NULL,
    evidencia VARCHAR(200) NULL,
    huella_sha256 CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NULL,
    id_operador INT NULL,
    creada DATETIME (6) NOT NULL,
    actualizada DATETIME (6) NOT NULL,
    comprobante_abierto INT GENERATED ALWAYS AS ( CASE WHEN estado IN ( 'RESERVADA', 'DESCONOCIDA', 'CONFIRMADA', 'RECHAZO_CONFIRMADO' ) THEN id_comprobante ELSE NULL END) STORED,
    CONSTRAINT uq_tentativa_orden UNIQUE ( proveedor, id_orden_externa ),
    CONSTRAINT uq_tentativa_captura UNIQUE ( proveedor, id_captura_externa ),
    CONSTRAINT uq_tentativa_abierta UNIQUE ( comprobante_abierto ),
    CONSTRAINT ck_tentativa_estado CHECK ( estado IN ( 'RESERVADA', 'DESCONOCIDA', 'CONFIRMADA', 'RECHAZO_CONFIRMADO', 'CONSOLIDADA', 'RECHAZADA' )),
    CONSTRAINT ck_tentativa_importes CHECK ( total_pen > 0 AND monto_usd > 0 AND tipo_cambio > 0 AND version >= 0 ),
    INDEX ix_tentativa_pendiente ( estado, actualizada )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

ALTER TABLE usuario ADD CONSTRAINT fk_usuario_rol FOREIGN KEY ( id_rol ) REFERENCES rol ( id_rol );
ALTER TABLE obra ADD CONSTRAINT fk_obra_cliente FOREIGN KEY (id_cliente) REFERENCES cliente (id_cliente);
ALTER TABLE partida ADD CONSTRAINT fk_partida_obra FOREIGN KEY ( id_obra ) REFERENCES obra ( id_obra );
ALTER TABLE avance_partida ADD CONSTRAINT fk_avance_partida FOREIGN KEY ( id_partida ) REFERENCES partida ( id_partida );
ALTER TABLE avance_partida ADD CONSTRAINT fk_avance_usuario FOREIGN KEY ( id_usuario ) REFERENCES usuario ( id_usuario );
ALTER TABLE partida_material ADD CONSTRAINT fk_pm_partida FOREIGN KEY ( id_partida ) REFERENCES partida ( id_partida );
ALTER TABLE partida_material ADD CONSTRAINT fk_pm_material FOREIGN KEY ( id_material ) REFERENCES material ( id_material );
ALTER TABLE compra_material ADD CONSTRAINT fk_compra_proveedor FOREIGN KEY ( id_proveedor ) REFERENCES proveedor ( id_proveedor );
ALTER TABLE detalle_compra ADD CONSTRAINT fk_detalle_compra FOREIGN KEY ( id_compra ) REFERENCES compra_material ( id_compra );
ALTER TABLE detalle_compra ADD CONSTRAINT fk_detalle_material FOREIGN KEY ( id_material ) REFERENCES material ( id_material );
ALTER TABLE consumo_material ADD CONSTRAINT fk_consumo_partida FOREIGN KEY ( id_partida ) REFERENCES partida ( id_partida );
ALTER TABLE consumo_material ADD CONSTRAINT fk_consumo_material FOREIGN KEY ( id_material ) REFERENCES material ( id_material );
ALTER TABLE consumo_material ADD CONSTRAINT fk_consumo_usuario FOREIGN KEY ( id_usuario ) REFERENCES usuario ( id_usuario );
ALTER TABLE asistencia ADD CONSTRAINT fk_asistencia_empleado FOREIGN KEY ( id_empleado ) REFERENCES empleado ( id_empleado );
ALTER TABLE asistencia ADD CONSTRAINT fk_asistencia_obra FOREIGN KEY ( id_obra ) REFERENCES obra ( id_obra );
ALTER TABLE produccion_empleado ADD CONSTRAINT fk_produccion_empleado FOREIGN KEY ( id_empleado ) REFERENCES empleado ( id_empleado );
ALTER TABLE produccion_empleado ADD CONSTRAINT fk_produccion_partida FOREIGN KEY ( id_partida ) REFERENCES partida ( id_partida );
ALTER TABLE cierre_planilla ADD CONSTRAINT fk_cierre_obra FOREIGN KEY ( id_obra ) REFERENCES obra ( id_obra );
ALTER TABLE cierre_planilla ADD CONSTRAINT fk_cierre_usuario FOREIGN KEY ( id_usuario ) REFERENCES usuario ( id_usuario );
ALTER TABLE ingreso ADD CONSTRAINT fk_ingreso_obra FOREIGN KEY ( id_obra ) REFERENCES obra ( id_obra );
ALTER TABLE ingreso ADD CONSTRAINT fk_ingreso_pago FOREIGN KEY (id_pago) REFERENCES pago (id_pago);
ALTER TABLE egreso ADD CONSTRAINT fk_egreso_obra FOREIGN KEY ( id_obra ) REFERENCES obra ( id_obra );
ALTER TABLE egreso ADD CONSTRAINT fk_egreso_compra FOREIGN KEY ( id_compra ) REFERENCES compra_material ( id_compra );
ALTER TABLE egreso ADD CONSTRAINT fk_egreso_cierre FOREIGN KEY ( id_cierre ) REFERENCES cierre_planilla ( id_cierre );
ALTER TABLE valorizacion ADD CONSTRAINT fk_valorizacion_obra FOREIGN KEY ( id_obra ) REFERENCES obra ( id_obra );
ALTER TABLE comprobante ADD CONSTRAINT fk_comprobante_valorizacion FOREIGN KEY ( id_valorizacion ) REFERENCES valorizacion ( id_valorizacion );
ALTER TABLE pago ADD CONSTRAINT fk_pago_obra FOREIGN KEY ( id_obra ) REFERENCES obra ( id_obra );
ALTER TABLE pago ADD CONSTRAINT fk_pago_valorizacion FOREIGN KEY ( id_valorizacion ) REFERENCES valorizacion ( id_valorizacion );
ALTER TABLE pago ADD CONSTRAINT fk_pago_comprobante FOREIGN KEY ( id_comprobante ) REFERENCES comprobante ( id_comprobante );
ALTER TABLE pago ADD CONSTRAINT fk_pago_ingreso FOREIGN KEY ( id_ingreso_generado ) REFERENCES ingreso ( id_ingreso );
