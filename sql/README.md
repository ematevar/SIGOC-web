# SQL de SIGOC

- Esquema vigente: `src/main/resources/db/migration`, aplicado sólo por Flyway.
- Semillas mínimas: migraciones versionadas; no crean cuentas demo.
- Fixtures destructivos/optativos: `sql/fixtures/dev`, sólo para QA desechable.
- Referencias anteriores: `sql/historico`, no ejecutar como cadena nueva.
- Expansión v4: conservada para regresión histórica; no es un instalador.

La instalación y transición soportadas están en
[`docs/instalacion-flyway.md`](../docs/instalacion-flyway.md).
