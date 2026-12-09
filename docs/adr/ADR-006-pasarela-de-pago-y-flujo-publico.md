# ADR-006: pasarela de pago y flujo público desacoplado

Estado: aceptado. Fecha: 2026-12-09.

## Contexto

El cliente de una obra paga una valorización sin tener cuenta en SIGOC. El pago cruza
dos sistemas (SIGOC y la pasarela) que pueden fallar a mitad de camino: una captura
puede quedar aceptada por PayPal sin que SIGOC alcance a registrarla, o el cliente puede
recargar la página y pagar dos veces.

## Decisión

1. **Enlace público con vigencia** (`/pago/{codigoPago}`, `PAGO_ENLACE_HORAS`, 72 h por
   defecto). El portal (`pago-publico.html` + `pago-publico.js`) es independiente del
   panel interno: no usa sesión, solo `/api/public/pagos/{codigo}`.
2. **Dos medios detrás de puertos:** `PasarelaTarjetaPort` (tarjeta simulada con Luhn;
   termina en `0002` o CVV `999` para simular rechazo) y `PasarelaPagoExternaPort`
   (`PayPalSandboxAdapter`, REST v2, USD con el tipo de cambio vigente). Cambiar de
   pasarela es cambiar un adaptador.
3. **Captura durable e idempotente:** cada intento se persiste como `tentativa_captura`
   antes de llamar al proveedor; los reintentos reutilizan la misma reserva y el
   resultado se consolida como Pago–Ingreso 1:1 en una transacción. Una respuesta
   incierta deja el comprobante en `PENDIENTE_CAPTURA`: el portal oculta los medios de pago
   y pide contactar a contabilidad, que resuelve con evidencia
   (`/api/pagos/capturas/{id}/resolver`).
4. **Protecciones del portal:** 5 intentos rechazados bloquean el enlace temporalmente,
   límite de 60 solicitudes/min por origen (ADR-004), `return_url` construido desde
   `APP_BASE_URL` (nunca desde cabeceras `Host`) y `PAGO_CAPTURAS_HABILITADAS=false`
   para suspender cobros nuevos sin afectar la recuperación.
5. **Credenciales fuera del código:** `PAYPAL_CLIENT_ID` y `PAYPAL_CLIENT_SECRET` en
   `.env`; sin ellas el botón de PayPal se deshabilita con una explicación y la tarjeta
   simulada sigue disponible.

## Consecuencias

- No hay doble cobro por recarga, doble clic ni respuesta perdida del proveedor.
- Un fallo o demora de PayPal (timeout de `PAYPAL_TIMEOUT_SECONDS`) se muestra como un
  mensaje claro, no como error 500, y el estado se vuelve a consultar antes de ofrecer
  otro intento.
- Costo: el flujo es más complejo que una llamada directa y requiere un procedimiento
  operativo de recuperación (`docs/fase-2/recuperacion-captura.md`).

## Evidencia

- `modules/cobranza/infrastructure/controllers/PublicPagoController.java`.
- `modules/cobranza/application/usecases/AplicarResultadoCaptura.java`,
  `ConsultaEnlacePagable.java`; puertos en `modules/cobranza/domain/ports/out`.
- Pruebas: `CapturaDurableMySqlIT`, `CapturaInterrumpidaLineaBaseMySqlIT`,
  `scripts/fase3-publico.test.cjs`.
