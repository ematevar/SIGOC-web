# ADR-007: fronteras de datos y extracción gradual

Estado: aceptado para el monolito modular; integración distribuida propuesta,
todavía no implementada. Fecha: 2026-12-03.

## Contexto y decisión

SIGOC conserva una BD MySQL y transacciones locales. Una frontera de paquetes
no convierte automáticamente cada módulo en un servicio desplegable. Las
migraciones Flyway y las restricciones del baseline son la autoridad del
esquema; la aplicación usa JPA validate. No se extrae ningún servicio en esta
remediación ni se implementan brokers, outbox o consumidores todavía.

Cobranza y Finanzas permanecerán co-ubicados en la primera etapa. También las
operaciones de compra/stock/egreso y cierre de planilla/egresos conservan su
atomicidad actual hasta definir un protocolo de integración que la sustituya.
`ConsolidacionPago` y `RegistroFinancieroEnTransaccion` siguen usando la misma
transacción de escritura. No se reemplaza una llamada local por HTTP suponiendo
que el commit/rollback se extenderá a otro proceso.

## Un propietario de escritura por tabla

| Tabla | Propietario único | Responsabilidad |
| --- | --- | --- |
| rol | Identidad | Catálogo de roles, cambios por migración autorizada |
| usuario | Identidad | Identidad, credenciales y estado |
| intento_login | Identidad | Bloqueos e intentos de autenticación |
| cliente | Clientes | Maestro de clientes |
| obra | Obras | Planificación y estado de obra |
| partida | Obras | Partidas y pesos presupuestales |
| avance_partida | Obras | Avance físico |
| partida_material | Obras | Presupuesto material de una partida |
| material | Abastecimiento | Catálogo y saldo de stock |
| proveedor | Abastecimiento | Maestro de proveedores |
| compra_material | Abastecimiento | Cabecera de compra |
| detalle_compra | Abastecimiento | Detalle y subtotal de compra |
| consumo_material | Abastecimiento | Consumo y movimiento de stock |
| empleado | Personal | Trabajadores y jornal vigente |
| asistencia | Personal | Asistencia e historial de bajas |
| plantilla_facial | Personal | Plantillas cifradas, consentimiento y revocación (V5) |
| produccion_empleado | Personal | Producción del trabajador |
| cierre_planilla | Personal | Cierre y total congelado |
| valorizacion | Cobranza | Valorización y avance a corte |
| comprobante | Cobranza | Documento emitido y enlace de cobro |
| pago | Cobranza | Resultado e identidad del pago |
| tipo_cambio | Cobranza | Tasa vigente usada para cotizar |
| tentativa_captura | Cobranza | Reserva durable y recuperación del proveedor |
| ingreso | Finanzas | Registro financiero canónico de ingresos |
| egreso | Finanzas | Registro financiero por origen |
| auditoria_evento | Auditoría | Inserción de eventos históricos |

Con V5 son 26 tablas de negocio; el baseline V1 contiene 25. `flyway_schema_history` pertenece a la infraestructura
de migración, no es un contexto de negocio. Un servicio futuro puede agrupar
varios de estos propietarios si su cohesión/atomicidad lo justifica. El rol de
migración tiene permisos de mantenimiento; no constituye otro propietario de
escrituras de negocio.

## Lecturas entre módulos en esta etapa

`ConsultaDependenciasObraPorModulosAdapter` compone cuatro contratos:
`ConsultaMovimientosObrasApi`, `ConsultaMovimientosPersonalApi`,
`ConsultaMovimientosFinanzasApi` y `ConsultaMovimientosCobranzaApi`.
Cada implementación sólo consulta repositorios de su propietario y considera
los mismos siete orígenes activos que la guarda anterior: partida, asistencia,
cierre, ingreso, egreso, valorización y pago. La composición participa en la
transacción del llamador y no agrega locks ni conexiones a otros servidores.
Los casos de `GuardasSqlMySqlIT` verifican cada origen y su baja/reactivación.

La proyección de ingreso por pago se consulta mediante una API de Finanzas.
Para listados, `buscarIds` carga lotes de hasta 1000 identidades, evitando N+1.
No hay una segunda columna financiera persistida en pago.

Reportes conserva consultas agregadas de lectura en el esquema compartido como
excepción explícita del monolito. No escribe tablas de otros propietarios y ya
no decide el modelo consultando metadatos del servidor. El esquema esperado es
completo y validado por Flyway/JPA: no se oculta una tabla ausente mediante un
reporte alternativo. La introspección de esquema de la herramienta de transición
es infraestructura de migración, no lógica de reportes.

Estas APIs locales no son aún contratos HTTP ni garantizan consistencia cuando
se distribuyan. La guarda actual se apoya en la transacción local. Antes de una
extracción hay que decidir cómo validar obra operable y movimientos concurrentes
sin asumir que una respuesta remota reserva el estado de otro servicio.

Las guardas de partida y la comprobación pago/ingreso de `integration/read`
conservan lecturas compartidas explícitas, registradas en el inventario SQL.
No se declara eliminado todo JOIN entre propietarios: esas guardas y los
reportes son trabajo de integración pendiente antes de una separación física.

## Diseño objetivo antes de separar bases

### Publicación durable y consumidores idempotentes

El propietario confirma su cambio y una fila outbox en la misma transacción.
Un publicador entrega al menos una vez y marca la publicación confirmada;
reintenta sin crear una nueva identidad del evento. No publica primero y luego
intenta confirmar la BD. Caer después de publicar y antes de marcar puede
repetir la entrega, por lo que el consumidor debe deduplicar.

El sobre propuesto incluye `event_id`, `event_type`, `schema_version`,
`aggregate_id`, `occurred_at`, `correlation_id`, `causation_id` y payload con
identidades de origen e importes/moneda decimales explícitos. No incluye PAN,
CVV ni secretos del proveedor. La versión del contrato se revisa con sus
consumidores y no depende del nombre de una entidad JPA.

El consumidor persiste inbox y efecto de negocio en una transacción local.
`(consumer,event_id)` único elimina entregas repetidas; una clave de negocio
adicional por pago/captura evita doble ingreso aunque lleguen eventos distintos
para el mismo origen. La identidad del proveedor mantiene su comparación exacta.
No se afirma entrega exactamente una vez de extremo a extremo.

### Conciliación financiera

Al separar Cobranza y Finanzas, distinguir captura confirmada, registro
financiero pendiente, registro confirmado y discrepancia. Un ingreso ausente no
habilita otra captura. Una confirmación de registro actualiza la proyección de
Cobranza y permite informar el estado, con trazabilidad del evento.

El consumidor registra el ingreso una sola vez por origen. Un proceso de
conciliación compara pagos confirmados, confirmaciones financieras y evidencia
del proveedor; reintenta publicación/registro, no el cargo indiscriminadamente.
Las discrepancias se supervisan y auditan. Una saga/orquestación sólo se añade
cuando el proceso distribuido y sus compensaciones se hayan definido; no se
deshace un cargo externo revirtiendo una transacción SQL local.

La tabla durable actual aporta identidad y recuperación del proveedor; no es
una outbox ni un inbox. Esos componentes y sus pruebas de caída/duplicación
pertenecen al trabajo previo a la futura extracción.

### Proyecciones y reportes

El modelo de lectura de reportes se alimentará por eventos y conservará su
checkpoint, versión y política de reconstrucción. Se probarán duplicados,
eventos fuera de orden, retraso y consistencia de totales. Consultas pequeñas
pueden componerse por APIs; los reportes agregados no harán JOIN a esquemas
privados de varios servicios.

Antes de separar, acordar el retraso admisible, qué pantalla exige consistencia
inmediata y cómo mostrar datos pendientes. No se promete consistencia eventual
sin definir sus consecuencias financieras y de UX.

## Consecuencias y despliegue

- Se mantiene el monolito y sus garantías locales. La separación física no es
  requisito académico para mostrar fronteras y contratos correctos.
- Un servidor MySQL común puede alojar esquemas aislados en la primera
  extracción; cada servicio tendrá permisos sólo en su esquema y sin FK hacia
  bases privadas ajenas. Las referencias externas serán contratos/identidades.
- V3 retira una columna utilizada por binarios anteriores. No arrancar esos
  binarios contra el esquema nuevo. La transición por sombra conserva la fuente;
  un rollback operativo debe restaurar conjuntamente versión de aplicación y
  configuración hacia la fuente conservada, no improvisar un down-DDL.
- No se reescriben migraciones Flyway ya distribuidas para aplicar formato.
  Los cambios futuros son nuevas versiones y se comprueban con upgrades desde
  baselines soportados.
- La carrera asistencia/cierre caracterizada originalmente en
  `docs/fase-1/deltas.md` se corrige en la remediación de seguridad mediante
  el lock compartido de obra. La regresión exige que el cierre incluya toda
  asistencia confirmada antes de él y rechace registros posteriores.
- Antes de un entorno real: ensayar copia de datos representativa, reconciliar
  datos rechazados por preflight, probar backup/rollback, revisar secretos, TLS,
  hosts MySQL, grants y aprobación de los contratos asíncronos.

## Verificación y fuentes

GATE 1 prueba instalación CLI/Flyway, JPA validate, fixture e importación por
sombra. GATE 2 mantiene toda la regresión e intenta anomalías/privilegios por SQL
directo. GATE 3 vuelve a ejecutar compilación, toda la suite y las políticas
modulares tras sustituir las lecturas compartidas de la guarda. Los verificadores
consumen reportes de esta ejecución, no un manifiesto histórico como prueba de
la compatibilidad actual.

Referencias: [inicialización Flyway en Spring Boot](https://docs.spring.io/spring-boot/how-to/data-initialization.html),
[límites de transacciones de migración](https://documentation.red-gate.com/fd/schema-model-273973399.html),
[persistencia por servicio](https://docs.aws.amazon.com/prescriptive-guidance/latest/modernization-data-persistence/database-per-service.html)
y [transactional outbox](https://docs.aws.amazon.com/prescriptive-guidance/latest/cloud-design-patterns/transactional-outbox.html).
