# Recuperación supervisada de capturas

## Flujo vigente

Hay una única implementación: ProcesarPagoExterno. Primero reserva una tentativa
con identidad proveedor/orden y snapshot PEN/USD/tipo de cambio; después invoca
al proveedor fuera de la transacción; persiste el resultado y consolida
Pago–Ingreso 1:1. Un timeout conserva PENDIENTE_CAPTURA y no autoriza recaptura.
El replay devuelve el mismo pago o continúa la consolidación de un resultado
confirmado, sin llamar de nuevo al proveedor para capturar.

No hay datos productivos ni capturas antiguas que migrar. Las migraciones Flyway
V1–V4 se conservan; el arranque exige tablas e índices válidos. No usar SQL
histórico manual como cadena de instalación ni Hibernate update/create-drop.

## Suspensión y configuración

`PAGO_CAPTURAS_HABILITADAS=false` (propiedad
`sigoc.pago.capturas-habilitadas=false`) impide crear órdenes y reservar capturas
nuevas. Requiere reinicio coordinado de la aplicación. Las tentativas ya
reservadas continúan disponibles para consulta, replay local y resolución.
Una solicitud que ya cruzó la reserva antes de parar el proceso puede haber
llegado al proveedor: comprobar su estado, no asumir rechazo.

No existe modo alternativo ni reversión a LEGACY. Eliminar la propiedad retirada
`sigoc.pago.modo-captura` del entorno: el arranque la rechaza para evitar
interpretar una configuración obsoleta como válida. Un rollback de binario
debe conservar el esquema y las tentativas, nunca perder evidencia de cargos.

## Acceso operativo autenticado

CONTADOR conserva PROCESAR_PAGO. GERENTE recibe discrepancias; su intervención
no autoriza otro cargo ni sustituye el permiso de resolución.

- `GET /api/pagos/capturas/pendientes`: lista tentativas pendientes y anomalías
  de integridad. Una reserva sin tentativa aparece como
  INCONSISTENCIA_SIN_TENTATIVA y no se inventa una correlación para resolverla.
- `POST /api/pagos/capturas/{idTentativa}/resolver`: multipart/form-data, con
  parte `resolucion` de tipo application/json y parte `documento` binaria.
- Ambas rutas requieren sesión de CONTADOR revalidada. El POST requiere
  X-CSRF-TOKEN de esa misma sesión. Actor y rol proceden exclusivamente de la
  sesión; no se reciben en el cuerpo. HTTPS obligatorio fuera de tests aislados.
- El documento debe medir entre 1 byte y 2 MB; el request completo tiene límite
  de 3 MB. No se utiliza el nombre enviado como ruta de almacenamiento.

La parte JSON contiene versionEsperada, proveedor, orden, captura, monto,
moneda, resultado (APROBADO/RECHAZADO/DESCONOCIDO), referencia y huellaSha256.
Versión obligatoria y no negativa; identificadores e importes acotados.
No hay pantalla dedicada en esta entrega: usar un cliente HTTP autenticado
con estas partes, cookie de sesión y CSRF, manteniendo sus archivos privados
fuera de Git. No guardar cookies, tokens o evidencias privadas en el repositorio.

## Procedimiento de resolución

1. Consultar pendientes; identificar comprobante, tentativa, versión, proveedor,
   orden y snapshot. Comprobar idempotencia, estados y Pago–Ingreso 1:1.
2. Obtener evidencia de esa captura por un canal oficial del proveedor: cuenta
   receptora, order ID, capture ID, resultado, importe, moneda y fecha. Una orden
   COMPLETED no basta por sí sola. Un timeout no demuestra rechazo. No recapturar.
3. Conservar el original en un repositorio con acceso controlado y retención
   definida. Enviar sus bytes y SHA-256 exacto con una referencia recuperable.
   La aplicación valida hash, correlación y reglas; el hash no autentica al
   proveedor. CONTADOR debe comprobar la procedencia antes de resolver.
4. APROBADO exige captura identificada, USD e importe acorde al snapshot
   (tolerancia máxima 0.02). RECHAZADO exige rechazo firme de esa operación.
   Si falta certeza, usar DESCONOCIDO: la reserva permanece pendiente.
5. Enviar POST con la versión consultada. La evidencia confirmada se registra
   antes de la consolidación financiera; una caída intermedia permite reanudar
   sin otro cargo. Una versión obsoleta o evidencia contradictoria no se impone.
6. Verificar resolución y auditoría CAPTURA_EVIDENCIA_VERIFICADA y
   CAPTURA_RESOLUCION_SUPERVISADA, operador, referencia/hash y vínculo 1:1.
   Repetir una resolución coherente devuelve el mismo pago, sin otro ingreso.
7. Discrepancias de identidad, importe, moneda o estado mantienen la reserva y
   generan CAPTURA_ESCALADA_GERENTE. Documentar el expediente y escalar a GERENTE.
   No resolver con DELETE/UPDATE manual, recaptura ni una nueva orden alternativa.

## Verificación

`./mvnw.cmd -B clean verify` y el verificador G0–G7 ejecutan pruebas unitarias,
MySQL real efímero, navegador y caída de procesos. Incluyen resolución HTTP
autenticada, CSRF, permisos, límites, evidencia, replay y auditoría. No generan
cargos reales. El ensayo local de proveedor usa respuestas controladas;
la aceptación de un despliegue real exige validar sus credenciales, TLS y canal
de obtención de evidencia. No hay consulta automática al proveedor implementada.
