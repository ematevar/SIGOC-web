# Normalización, snapshots e integridad de SIGOC

SIGOC sigue siendo un monolito modular. Este documento distingue hechos
canónicos, datos derivados y copias históricas. No afirma que todos los campos
materializados cumplan una 3FN estricta ni que una PK artificial sea suficiente
para demostrarla.

## Dependencias e identidades principales

| Relación | Claves/dependencias de negocio | Decisión |
| --- | --- | --- |
| Rol | `id_rol`, `nombre_rol` único | Catálogo mínimo por nombre; IDs no son permisos |
| Usuario | `id_usuario`, `usuario_login` único | Rol referenciado; clave sólo como hash |
| Cliente | `id_cliente`, documento único | Maestro de identidad del cliente |
| Obra | `id_obra` determina planificación y vínculo opcional al cliente | Nombre de cliente como snapshot explícito, descrito abajo |
| Partida-material | `(id_partida,id_material)` único | Cantidad presupuestada propia de la partida |
| Compra | `(id_proveedor,numero_comprobante)` único | Cabecera y detalles se confirman en la misma transacción |
| Asistencia | Empleado/obra/fecha sólo para filas activas | Columna generada e índice único; bajas históricas múltiples |
| Detalle de compra | Cantidad/precio determinan subtotal redondeado | Materialización protegida por CHECK |
| Valorización/comprobante | Un comprobante por valorización | Se conserva identidad y vínculo referencial |
| Pago vinculado | Comprobante determina valorización y obra | Comprobante es referencia canónica; las copias de IDs quedan verificadas por FK compuestas |
| Pago manual | Obra, sin comprobante ni valorización | CHECK impide referencias parciales |
| Ingreso de pago | `id_pago` único cuando no es NULL | Único vínculo persistido entre ingreso y pago |
| Egreso de compra | `id_compra` único entre activos | Columna generada; bajas históricas múltiples |
| Egreso de planilla | Un cierre puede producir varios egresos | No imponer unicidad global sobre `id_cierre` |

La identidad serie/número y su representación `serie_numero` requieren
coherencia en el dominio; no se etiqueta automáticamente esa representación
como una violación de 3FN si representa una clave candidata. No se asigna un
porcentaje de normalización sin documentar todas las dependencias funcionales.

## Una fuente de verdad para pago e ingreso

`ingreso.id_pago` es la única referencia almacenada. Se retiró
`pago.id_ingreso_generado`. El campo `idIngresoGenerado` del modelo de respuesta
se conserva por compatibilidad HTTP, como proyección consultada a Finanzas a
través de `ConsultaIngresoPorPago`; no se escribe en la tabla pago.

Antes de retirar el espejo, V3 verifica referencias legacy y recupera en
`ingreso.id_pago` los vínculos unívocos que sólo estaban en el espejo. Una
contradicción se rechaza; no se elige ni repara un vínculo financiero a ciegas.

Las FK compuestas comprueban comprobante/valorización, valorización/obra y
pago/ingreso/obra/importe. No se permite pagar el comprobante de otra obra.
Ingreso manual conserva `id_pago=NULL`; la unicidad no impide varios ingresos
manuales. Los ID de valorización/obra presentes en un pago vinculado son
redundancias deliberadas verificadas, no fuentes independientes editables.

## Snapshots que se conservan

- `auditoria_evento.usuario_login/rol`: identidad y rol al producirse el evento;
  no reconstruirlos desde el usuario actual. Columnas JPA no actualizables y
  privilegios de ejecución únicamente SELECT/INSERT en la bitácora.
- `pago.tipo_cambio`, moneda e importes de cobro: condiciones aplicadas en esa
  operación. La tasa vigente de `tipo_cambio` puede cambiar; enlazar únicamente
  al maestro mutable alteraría el significado histórico.
- Importes y fecha de comprobante emitido: hechos del documento emitido, no una
  vista recalculada con presupuesto o tasas actuales.
- `cierre_planilla.monto_total` y egresos producidos por cierre: resultado
  congelado de la operación. Un cambio posterior de jornal no recalcula un
  cierre. La representación actual no constituye un sistema completo de
  versionado de contratos laborales.
- `obra.cliente`: nombre/texto elegido al último guardado de la obra. Si hay
  `id_cliente`, el guardado valida el maestro y refresca esta copia; cambiar el
  maestro no reescribe automáticamente obras. Si no hay ID, es texto manual.
  Una obra cerrada no es editable. No representa siempre el nombre actual del
  catálogo ni un historial completo con fecha de cada versión del nombre; si
  se necesita ese historial, requiere un modelo temporal explícito adicional.

## Materializaciones operativas

`detalle_compra.subtotal = ROUND(cantidad * precio_unitario, 2)` es una decisión
deliberada de almacenamiento derivado. V3 impone un CHECK exacto. Los DECIMAL
positivos y el redondeo del dominio coinciden con el redondeo monetario MySQL.
El CHECK evita anomalías; no elimina por sí mismo la dependencia funcional ni
convierte la materialización en un hecho independiente en 3FN estricta.

`compra_material.total` resume los detalles. La suma se calcula y confirma con
cabecera, detalles y stock en la misma transacción de compra. No se declara un
CHECK entre filas que MySQL no pueda garantizar.

`material.stock_actual` es un saldo materializado. Compras/consumos lo actualizan
mediante el propietario de stock y bloqueo pesimista dentro de la transacción
de la operación. Los CHECK evitan saldo negativo; la conciliación de movimientos
no se sustituye por ese límite numérico.

Totales de valorización, cierre y reportes deben interpretarse con su contexto:
un cierre emitido es histórico; una consulta de avance actual es una proyección.
No se normalizan todos los importes suprimiendo indiscriminadamente su historia.

## Restricciones y borrado lógico

V3 comprueba datos existentes antes de los ALTER persistentes. Rechaza
duplicidades activas, referencias contradictorias, subtotales inválidos y bajas
sin fecha. En una transición por sombra, la fuente permanece intacta aunque el
destino no pueda avanzar: no conmutar hasta resolver y verificar el destino.

En las 21 tablas con `activo` y `fecha_borrado` se exige exactamente:
`(activo=1 AND fecha_borrado IS NULL) OR (activo=0 AND fecha_borrado IS NOT NULL)`.
Reactivar también limpia la fecha. Los datos y pruebas que preparaban una baja
deben completar ambos campos; no se retira el CHECK para aceptar un fixture.

Asistencia y egreso utilizan índices únicos con una expresión generada que
devuelve NULL para bajas. No se usa `UNIQUE(...,activo)`, que permitiría como
máximo una baja por identidad.

Los controles de `tentativa_captura` (identidad de orden/captura, tentativa
abierta, estado, importes positivos y versión) se mantienen. V3 no altera esa
tabla. La coordinación de una captura y el registro financiero sigue siendo
local y transaccional; todavía no se extraen servicios.

## Credenciales y bitácora append-only

`sql/admin/aprovisionar_usuarios.sql` se ejecuta como administrador contra la
base destino ya migrada. Recibe dos contraseñas de sesión de al menos 20
caracteres y rechaza cuentas preexistentes para no heredar grants ni roles.
El script no contiene claves reales ni modifica usuarios existentes.

- `sigoc_migrator`: DDL y DML necesarios en el esquema destino, sin GRANT OPTION
  ni CREATE USER. Configurar `DB_MIGRATOR_USERNAME/PASSWORD` para Flyway.
- `sigoc_app`: SELECT/INSERT/UPDATE donde hay operaciones de negocio;
  SELECT/INSERT en movimientos financieros inmutables y auditoría; SELECT en
  roles e historial Flyway. Sólo intento_login necesita borrado físico para su
  ciclo de bloqueo. No tiene privilegios DDL.

El repositorio de auditoría expone sólo save y lecturas, sin delete ni métodos
de actualización. La prueba arranca realmente el contexto con usuario aplicativo
y usuario Flyway separados, inserta un evento y comprueba que MySQL rechaza
UPDATE, DELETE y ALTER de la bitácora con el usuario de ejecución.

Separar usuarios no aísla secretos dentro de un mismo proceso: si la aplicación
conserva también la contraseña del migrador, un compromiso completo del proceso
podría recuperarla. Para un entorno real se recomienda ejecutar las migraciones
en un job separado y retirar esa credencial del runtime; tras migrar, el servicio
puede arrancar con Flyway deshabilitado y JPA validate, usando sólo sigoc_app.
El arranque integrado con dos credenciales se conserva para desarrollo y sus
pruebas, sin afirmar resistencia ante una aplicación/DBA comprometidos.

Antes de un entorno real deben restringirse los hosts/redes del usuario MySQL,
gestionar y rotar secretos, validar TLS y revisar el acceso administrativo. El
migrador/DBA mantiene privilegios de mantenimiento: esto no es almacenamiento
WORM ni evidencia criptográfica resistente a un administrador comprometido.

## Evidencia de GATE 2

`IntegridadFlywayMySqlIT` intenta las cinco anomalías por SQL directo, comprueba
los códigos MySQL 1062/1452/3819 según corresponda y verifica rechazos de
privilegios 1142. También conserva casos positivos: pagos manuales, redondeo,
planilla/manual, varias bajas históricas y controles de captura durable.

La aceptación exige además toda la regresión existente sobre MySQL con Flyway
y `ddl-auto=validate`, sin reemplazarla por los casos nuevos ni omitir escenarios.

## Origen de intentos y jornada de asistencia

V4 añade `pago.clave_origen`, una identidad técnica de sesión/conexión para
particionar el control de rechazos. No duplica el enlace financiero ni cambia
la fuente canónica `ingreso.id_pago`. El hash usa `ascii_bin`; INTERNO identifica
registros anteriores o ejecución sin contexto HTTP.

La asistencia resume una jornada por trabajador, obra y fecha. Los refrigerios
y reingresos requieren una tabla hija de marcaciones, diferida a la siguiente
entrega; no se deben representar multiplicando jornadas ni jornales.
