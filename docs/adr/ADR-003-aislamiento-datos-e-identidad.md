# ADR-003: aislamiento de bases de datos y protección de la identidad

Estado: aceptado. Fecha: 2026-12-09.

## Contexto

SIGOC guarda datos personales (DNI, asistencia, plantillas faciales) y credenciales.
Los microservicios procesan información enviada por el monolito y, si compartieran la
base, cualquier fallo o fuga en ellos expondría todo el sistema.

## Decisión

1. **Una base por dueño.** Solo el monolito accede a MySQL (`sigoc_db`). `ms-inteligencia`
   y `ms-analitica` no tienen base; `ms-notificaciones` usa H2 en su propio volumen
   (`notificaciones-datos`) y guarda solo `usuario:<id>`, el chat de Telegram y hashes de
   tokens de vinculación, nunca nombres ni DNI.
2. **Datos mínimos hacia afuera.** A `ms-analitica` viajan identificadores opacos y
   números; a Open-Meteo, solo el nombre de una ciudad; a Gemini, solo la imagen de la
   factura que la persona eligió (avisado en pantalla).
3. **La identidad pertenece al módulo `identidad`.** Las tablas `usuario`, `rol` e
   `intento_login` solo las escribe ese módulo. Los cinco roles (`ADMIN`, `GERENTE`,
   `RESIDENTE`, `ALMACENERO`, `CONTADOR`) se siembran por migración Flyway (V2) y no hay
   cuentas demo en las migraciones.
4. **Contraseñas con PBKDF2-HMAC-SHA256**, 600 000 iteraciones y sal aleatoria, en el
   formato `PBKDF2$600000$...`. Bloqueo tras 5 intentos, CAPTCHA de un solo uso y cambio
   obligatorio de la clave inicial.
5. **Flyway es la única autoridad del esquema** (`ddl-auto=validate`,
   `baseline-on-migrate=false`, `clean-disabled=true`), con credencial de migración
   distinta de la de la aplicación.
6. **Plantillas faciales cifradas** con AES-256 (`SIGOC_BIOMETRIA_CLAVE`); sin clave, la
   biometría responde 503 en lugar de guardar datos en claro.

## Consecuencias

- Comprometer un microservicio no da acceso a usuarios, pagos ni planillas.
- La estructura de `usuario`, `rol` y el hash PBKDF2 no cambia con las nuevas funciones:
  Telegram se vincula por sujeto opaco, no añadiendo columnas a `usuario`.
- Costo: los datos de avisos no se pueden consultar con un JOIN; se consultan por API.

## Evidencia

- `src/main/resources/db/migration/V1..V5`, `application.properties` (sección Flyway).
- `modules/identidad/infrastructure/adapters/Pbkdf2PasswordHasherAdapter.java`.
- `ms-notificaciones/src/main/resources/db/migration`, `compose.yaml` (volumen propio).
- Tabla de propietarios por tabla en ADR-007.
