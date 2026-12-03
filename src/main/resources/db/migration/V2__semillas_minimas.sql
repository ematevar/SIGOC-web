-- Datos minimos; no contiene credenciales ni usuarios de demostracion.
INSERT INTO rol(nombre_rol, activo) SELECT 'ADMIN',1 WHERE NOT EXISTS (SELECT 1 FROM rol WHERE nombre_rol='ADMIN');
INSERT INTO rol(nombre_rol, activo) SELECT 'GERENTE',1 WHERE NOT EXISTS (SELECT 1 FROM rol WHERE nombre_rol='GERENTE');
INSERT INTO rol(nombre_rol, activo) SELECT 'RESIDENTE',1 WHERE NOT EXISTS (SELECT 1 FROM rol WHERE nombre_rol='RESIDENTE');
INSERT INTO rol(nombre_rol, activo) SELECT 'ALMACENERO',1 WHERE NOT EXISTS (SELECT 1 FROM rol WHERE nombre_rol='ALMACENERO');
INSERT INTO rol(nombre_rol, activo) SELECT 'CONTADOR',1 WHERE NOT EXISTS (SELECT 1 FROM rol WHERE nombre_rol='CONTADOR');
INSERT INTO tipo_cambio(moneda_origen,moneda_destino,valor) SELECT 'USD','PEN',3.7500 WHERE NOT EXISTS (SELECT 1 FROM tipo_cambio WHERE moneda_origen='USD' AND moneda_destino='PEN');
