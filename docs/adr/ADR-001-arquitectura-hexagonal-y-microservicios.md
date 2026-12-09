# ADR-001: monolito modular hexagonal y microservicios de apoyo

Estado: aceptado. Fecha: 2026-12-09.

## Contexto

SIGOC gestiona obras civiles: planificación, abastecimiento, personal, finanzas y
cobranza. Esas operaciones comparten transacciones (una compra mueve stock y genera un
egreso; un pago genera un ingreso 1:1), por lo que repartirlas en servicios con bases
distintas obligaría a coordinar transacciones distribuidas. A la vez, el sistema integra
capacidades externas que cambian rápido o tienen credenciales sensibles: un modelo de IA
(Gemini), un bot de Telegram y modelos analíticos.

## Decisión

1. **Núcleo como monolito modular hexagonal.** Seis módulos de negocio en
   `com.sigoc.sigoc_web.modules`: `identidad`, `obras`, `abastecimiento`, `personal`,
   `finanzas` y `cobranza`. Cada uno se divide en `api` (contrato público),
   `domain` (modelos y puertos `in`/`out`), `application` (casos de uso) e
   `infrastructure` (controladores, JPA, clientes HTTP). El dominio no depende de Spring.
   Apoyan `support` (clientes, auditoría, autorización, notificaciones), `read/reportes`
   (modelo de lectura) y `shared/kernel` (tipos mínimos compartidos).
2. **Microservicios solo donde hay una frontera real**, todos sin acceso a la base de SIGOC:

   | Servicio | Puerto interno | Responsabilidad | Estado propio |
   | --- | --- | --- | --- |
   | `ms-inteligencia` | 8085 | Leer facturas con Gemini y verificar el QR de SUNAT | Ninguno |
   | `ms-notificaciones` | 8086 | Vincular cuentas y enviar avisos por Telegram | H2 en volumen propio |
   | `ms-analitica` | 8087 | Random Forest, Isolation Forest y regresión | Ninguno |

3. **El monolito habla con cada servicio por un puerto de salida** y un adaptador HTTP
   (`LectorFacturaHttpAdapter`, `NotificacionesHttpAdapter`, `ModelosHttpAdapter`). Si el
   servicio no está configurado o no responde, el adaptador lanza
   `ServicioNoDisponibleException` y la pantalla ofrece la alternativa manual.

## Consecuencias

- Las transacciones de negocio siguen siendo locales y atómicas (ver ADR-007).
- Cambiar Gemini por otra IA, o Telegram por otro canal, solo toca la carpeta
  `infrastructure` del servicio correspondiente.
- Una caída de un microservicio degrada una función, no el sistema: compras, avisos y
  reportes inteligentes muestran un mensaje y la operación principal continúa.
- Costo: cuatro imágenes que construir y desplegar; `ms-notificaciones` admite una sola
  instancia por bot (long polling).

## Evidencia en el código

- Reglas de dependencia vigiladas con ArchUnit:
  `src/test/java/com/sigoc/sigoc_web/ArquitecturaHexagonalFitnessTest.java`,
  `architecture/ReglasModulares.java`, y en el servicio de IA
  `ms-inteligencia/src/test/java/com/sigoc/inteligencia/arquitectura/ArquitecturaHexagonalTest.java`.
- Orquestación: `compose.yaml` (los servicios no publican puertos; solo `web` lo hace en
  `127.0.0.1`).
