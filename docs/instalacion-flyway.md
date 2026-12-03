# Instalación y transición de la persistencia

La autoridad del esquema es `src/main/resources/db/migration`. Hibernate usa
`ddl-auto=validate`; no crea ni modifica tablas. Flyway Community utiliza su
historial y checksums. `baseline-on-migrate=false` y `clean-disabled=true` son
los valores de ejecución. No se debe activar baselining automático para saltar
la comprobación de una base desconocida.

## Instalación limpia

1. Crear una base vacía con `utf8mb4` / `utf8mb4_unicode_ci` y credenciales de
   migración controladas. Crear la base requiere permisos del administrador:

   ```sql
   CREATE DATABASE sigoc_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
   ```

2. Configurar `DB_URL`, `DB_USERNAME` y `DB_PASSWORD`. Para el arranque inicial,
   Flyway necesita el usuario de migración; el aprovisionamiento separado de
   credenciales se documenta en `sql/admin/` cuando está habilitado ese perfil.
3. Ejecutar `./mvnw spring-boot:run` (Windows: `.\mvnw.cmd spring-boot:run`).
   Flyway aplica V1 (25 tablas del baseline coherente) y V2 (roles y tipo de
   cambio mínimo); las versiones siguientes aplican los nuevos invariantes.
   Hibernate valida después el mapeo real. No hay usuarios ni claves demo
   creados automáticamente por las migraciones.

No ejecutar en secuencia los scripts de `sql/historico/`: son referencias
anteriores, no otra ruta de instalación. El script aditivo v4 conservado en
`sql/` sólo mantiene la prueba histórica de expansión; no sustituye a Flyway.

## Base existente: transición controlada por BD sombra

Se soporta el baseline legacy completo de 24 tablas, o sus 25 tablas con
`tentativa_captura`, con las columnas declaradas en
`db/columnas-legacy-v1.properties`. Una instalación parcial o tablas/columnas
desconocidas se rechaza antes de migrar. Una base que ya tiene historial Flyway
se actualiza con Flyway normalmente, no con esta herramienta.

MySQL hace commits implícitos en DDL: una transacción Java no puede prometer el
rollback de un archivo de ALTER completo. Por eso esta ruta nunca modifica la
fuente: todo el DDL se ejecuta en una base sombra vacía y distinta. Si una nueva
restricción o la copia falla, no conmutar; reconciliar o descartar únicamente la
sombra bajo control del operador. La fuente y su backup se conservan.

1. Hacer backup verificado y detener las escrituras de la aplicación fuente.
2. Crear una base sombra vacía en la misma instancia MySQL. Dar al operador
   SELECT en la fuente y permisos de migración/DML en la sombra. No necesita
   UPDATE/DELETE/ALTER en la fuente.
3. Empaquetar `./mvnw -DskipTests package`. Configurar variables del proceso:
   `SIGOC_TRANSICION_JDBC_URL` (URL de la fuente), `SIGOC_TRANSICION_USER` y
   `SIGOC_TRANSICION_PASSWORD`. No poner la contraseña en argumentos ni Git.
4. Ejecutar la herramienta incluida en el jar:

   ```text
   java -Dloader.main=com.sigoc.sigoc_web.bootstrap.datos.TransicionBaseDatos -cp target/sigoc-web-0.0.1-SNAPSHOT.jar org.springframework.boot.loader.launch.PropertiesLauncher sigoc_origen sigoc_sombra
   ```

   Preflight de columnas -> Flyway hasta V1 en la sombra -> copia transaccional
   por orden referencial, sin escribir columnas generadas -> migraciones
   pendientes. No se desactivan FKs ni se usa `--force`. Se conserva cada ID y
   se cotejan conteos. La copia no puede decidir cómo reparar datos inválidos.
5. Arrancar una instancia de comprobación con `DB_URL` a la sombra y
   `ddl-auto=validate`. Revisar conteos, integridad, permisos y escenarios de
   aceptación; sólo entonces cambiar la configuración del servicio. La
   herramienta no cambia `DB_URL` ni borra la fuente automáticamente.

La prueba `InstalacionFlywayMySqlIT` ejecuta esta transición en MySQL efímero,
verifica que la fuente conserva datos y collation, rechaza destino no vacío y
arranca realmente JPA con `validate` sobre el destino.

## Semillas y fixtures

Las migraciones sólo incluyen roles y tipo de cambio mínimo. Las cuentas demo
de `sql/fixtures/dev/usuarios_iniciales_demo.sql` son optativas, para una base de
demostración; no se ejecutan por defecto ni se deben usar como aprovisionamiento
de un entorno real.

El fixture `sql/fixtures/dev/sigoc_datos_prueba.sql` borra historia de negocio.
Se ejecuta exclusivamente en una base desechable de desarrollo/QA, por un
operador autorizado, con la variable de sesión explícita:

```sql
USE sigoc_db;
SET @sigoc_fixture_autorizado = 1;
SOURCE sql/fixtures/dev/sigoc_datos_prueba.sql;
```

Un CHECK en una tabla temporal bloquea la ejecución antes de borrar si falta
la autorización. La limpieza usa DELETE ordenado y una transacción DML, incluye
capturas/pagos/comprobantes/valorizaciones y mantiene FKs activas. La variable no
es un mecanismo de autenticación: complementa el aislamiento de una BD de QA y
los privilegios del operador.

## Charset y excepciones

Todas las tablas de negocio usan `utf8mb4_unicode_ci`. Excepciones de columnas:

| Columnas | Collation | Motivo |
| --- | --- | --- |
| `tentativa_captura.id_tentativa` | `ascii_bin` | UUID, identidad exacta |
| `tentativa_captura.huella_sha256` | `ascii_bin` | Huella hexadecimal, comparación exacta |
| IDs de orden/captura externos en tentativa y pago | `utf8mb4_bin` | Identidades del proveedor sensibles a mayúsculas |

No hay relaciones de texto entre esas columnas y campos con otra collation.
Las tablas históricas no constituyen el esquema vigente. El historial Flyway es
propiedad de la herramienta; crear la base con la collation indicada evita
diferencias también en sus metadatos.

## GATE 1 reproducible

```powershell
.\mvnw.cmd -B -Dtest=InstalacionFlywayMySqlIT test
```

Usa exclusivamente MySQL 8.0.36 efímero: CLI real, Flyway, JPA validate,
fixtures con historia previa, cero huérfanos y transición por sombra. La prueba
falla si Docker no está disponible; no certifica nada contra H2 o create-drop.
