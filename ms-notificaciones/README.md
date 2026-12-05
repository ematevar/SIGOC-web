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
