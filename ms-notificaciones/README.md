# ms-notificaciones

Microservicio de SIGOC que envía avisos por Telegram. Java 21 y Spring Boot, con su propia
base de datos (H2 en `data/`); no accede a la base de SIGOC.

## Contrato v1

Todas las rutas exigen la cabecera `X-Api-Key`; solo `/actuator/health` es libre.
El sujeto tiene la forma `usuario:<id>`.

| Método y ruta | Uso |
|---|---|
| `PUT /api/v1/vinculos/{sujeto}` | Genera el enlace de un solo uso (10 minutos) |
| `GET /api/v1/vinculos/{sujeto}` | Indica si la cuenta está vinculada |
| `DELETE /api/v1/vinculos/{sujeto}` | Desvincula y descarta lo pendiente |
| `POST /api/v1/mensajes` | `{destinatarios, clave, texto}`; no repite la clave por destinatario |

## Crear el bot

1. En Telegram, abre **@BotFather**, envía `/newbot` y sigue los pasos.
2. Copia `.env.example` como `.env` y pega el token en `TELEGRAM_BOT_TOKEN`.
3. Pon en `NOTIFICACIONES_CLAVE_INTERNA` la misma clave aleatoria que en el `.env` de SIGOC.

El token permite controlar el bot. No lo subas a Git ni lo compartas; si se filtra,
revócalo en @BotFather con `/revoke`.

## Ejecutar

```
./mvnw spring-boot:run
```

Escucha en `127.0.0.1:8086`. Recibe mensajes por *long polling*, así que no necesita una URL
pública, pero solo puede haber **una instancia activa por bot**.

## Pruebas

```
./mvnw verify
```

No salen a internet: Telegram se simula.

## Recepción durable y recuperación

La migración aditiva `V2__bandeja_telegram.sql` incorpora una bandeja y un cursor propios.
Cada lote de Telegram y su cursor se guardan en una sola transacción antes de confirmar
la recepción al proveedor. Un reinicio recupera ese cursor y procesa la bandeja pendiente.
Solo se conservan el identificador de actualización, chat, comando normalizado y hash del
token: nunca el texto recibido ni el token de `/start` en claro. El hash se elimina al resolver.

El efecto de `/start` o `/stop` y el marcado `PROCESADO` se confirman en la misma transacción.
El mensaje de respuesta se envía después del commit, fuera de la transacción. Ese acuse
es de mejor esfuerzo: puede faltar si Telegram falla o el proceso cae después del commit;
el vínculo confirmado no se revierte ni se vuelve a aplicar por ese fallo. Esta garantía
no implica entrega exactamente una vez de los avisos salientes de la tabla `envio`.

Los errores de procesamiento reintentan con esperas de 5, 10, 20 y 40 segundos. Al quinto
fallo, la entrada queda `FALLIDO`, `/actuator/health` pasa a `DOWN` y se pausa el procesamiento
de entradas posteriores para no invertir el orden entre vinculación y baja. La recepción
sigue guardando nuevos mensajes; ninguno se descarta automáticamente. Monitorizar el
estado de salud, los errores y el espacio del volumen es necesario para intervenir a tiempo.

Para recuperar, un operador con acceso a la **base privada de ms-notificaciones** debe:

1. Detener la única instancia del servicio y respaldar el volumen `data/` completo.
2. Consultar `id, comando, estado, intentos, ultimo_error` de `telegram_entrada`, ordenados
   por `id`. No exportar chats ni hashes. Diagnosticar y corregir la causa antes de reintentar.
3. Rearmar exclusivamente la entrada revisada mediante una consulta parametrizada:

   ```sql
   UPDATE telegram_entrada
   SET estado='PENDIENTE', intentos=0, proximo_intento=CURRENT_TIMESTAMP
   WHERE id=? AND estado='FALLIDO';
   ```

4. Arrancar el servicio y verificar `PROCESADO`, salud `UP` y el vínculo esperado. Si el
   enlace de `/start` ya venció, su respuesta pedirá generar otro: no ampliar su caducidad.

No avanzar el cursor a mano, borrar entradas pendientes ni marcarlas procesadas para saltar
el bloqueo. Conservar el orden protege, especialmente, las solicitudes `/stop`.
Si el servicio no puede persistir el lote, no lo confirma a Telegram; una caída que exceda
la retención del proveedor puede perder mensajes todavía no recibidos. Respaldar el volumen
y atender la indisponibilidad sigue siendo necesario.

## Envíos, caídas y avisos repetidos

Cada intento se cuenta y reserva en la base **antes** de llamar a Telegram. La reserva dura
dos minutos: tras un reinicio no se repite inmediatamente un envío que podía seguir en curso,
y el contador no vuelve a cero. Hay como máximo cinco intentos, incluso si el proceso cae
después de que Telegram acepta el mensaje. Al vencer la última reserva sin confirmación
local, el envío pasa a `FALLIDO`. La unicidad `(sujeto, clave)` evita duplicar la entrada en
la cola, pero no permite garantizar entrega exactamente una vez en Telegram.

Un aviso puede repetirse cuando Telegram lo recibió pero se perdió su respuesta, o cuando
el proceso cayó antes de guardar `ENVIADO`. `FALLIDO` significa que se agotaron los intentos,
no que el destinatario necesariamente no recibió nada. Revisar la clave, el contador y la
evidencia del proveedor antes de cualquier reenvío supervisado; no borrar la fila ni reencolar
con otra clave automáticamente. Son avisos informativos: nunca deben disparar cobros ni
otras operaciones financieras. Una baja no puede retirar un mensaje ya aceptado por Telegram.

El envío y la consulta del bot tienen un plazo HTTP total de 10 segundos; la recepción larga
tiene como máximo 25 segundos de espera del proveedor más 10 segundos de margen. El plazo
incluye el cuerpo de la respuesta, no solo la espera entre fragmentos. Una respuesta de envío
sin `ok=true` y `message_id` válido se considera desconocida y sigue el reintento limitado.
Los clientes HTTP se cancelan al cerrar la aplicación y no se mantienen transacciones de
base abiertas mientras se espera a Telegram. Los avisos de 20 destinatarios se despachan en
el planificador de fondo; no son parte del tiempo de respuesta del navegador.
