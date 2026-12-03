# Línea base de FASE-0 (Ref: PR-0.00)

Este directorio registra caracterización, no aplica contratos ni refactorizaciones de Fase 1.
No cambian rutas, JSON, permisos, fórmulas, estados ni límites transaccionales.

## Procedencia

- HEAD inicial: `2157b97c142ae60cb3fcc0848828a54041487a79`.
- Plan: SHA-256 dfa35962f54ef86f2dd02b7329aab324cea10b25698103098bd4305f681be837.
- JDK de aceptación: Microsoft OpenJDK **21.0.13.0.2**; Maven wrapper **3.10.0**.
- MySQL de los IT: imagen **mysql:8.0.36**; Testcontainers contra Docker real.
- Antes de empezar había cambios de formato no comprometidos en
  `TransaccionalProxy.java` y `AutenticacionInterceptor.java`, además de archivos
  multimedia y `graphify-out/` sin seguimiento. No pertenecen a estos commits.
- `baseline.json` distingue HEAD de hashes del worktree. No exporta secretos.

Regenerar el inventario (Python estándar, sin paquetes adicionales):

```text
python scripts/fase0-inventory.py --output docs/fase-0/baseline.json
```

El inventario de anotaciones no sustituye el manifiesto de mappings comprobado
con el contexto MVC. Los nombres y tipos de DTO se caracterizan sin congelar
detalles variables como timestamps de error, códigos de pago aleatorios o metadatos PDF.

## Gates reproducibles

Configurar `JAVA_HOME` a Java 21. En el entorno de Codex de esta ejecución se usó
`DOCKER_HOST=tcp://127.0.0.1:2375` autorizado por el usuario; no se configura
ningún daemon, puerto o credencial desde el proyecto. No exponer ese endpoint a otra red.
Ryuk permanece habilitado salvo impedimento comprobado; si se deshabilita, limpiar
únicamente los contenedores creados por esta ejecución.

```text
mvnw.cmd test
mvnw.cmd verify
node --test scripts/fase0-frontend.test.cjs
```

Si la auto-adjunción Mockito es denegada por el sandbox, cargar como `-javaagent`
el **mismo mockito-core resuelto por Maven** mediante `-DargLine=...`; no cambiar
dependencias ni lógica de producción. Registrar el comando exacto y si sustituye
la instrumentación JaCoCo; cobertura no se interpreta como ejecutada si el agente
no estuvo activo. Los IT omitidos por Docker ausente no satisfacen G-F0.

## Invariantes y alcance

| Recorrido | Garantía a caracterizar |
| --- | --- |
| Compra | Una TX para cabecera/detalles, stock y egreso; rollback ante fallo intermedio. |
| Planilla | Cierre y egresos por trabajador atómicos; se incluyen asistencias válidas de empleados desactivados. |
| Pago | Pago/Ingreso y sus IDs cruzados, estados y auditoría coherentes en una TX. |
| Rechazo | Se conserva el intento con `PagoRechazadoException` donde así lo configura el proxy. |
| Pago externo | Reserva en TX nueva, HTTP fuera de TX y consolidación en TX nueva. |
| P4/P5 | Resultados de avance por propósito y conjunto real de estados de asistencia, sin unificar fórmulas. |
| P14 | Documentar reserva que sobrevive a interrupción y replay; no implementar recuperación de Fase 2. |

Los casos P14 describen el comportamiento actual con sus límites. No convierten
una reserva huérfana en una solución ni certifican la pasarela externa real.
Los fakes o un `Error` inyectado simulan fronteras del caso de uso; un IT con nuevo
contexto contra la misma BD comprueba persistencia local, sin afirmar caída de un proveedor.

## Criterios de salida

1. Historial `add:` con una responsabilidad por commit y trailer `Ref: PR-0.00`.
2. Cada commit compila y pasa pruebas unitarias; verificar también los commits
   desde su árbol Git, sin depender de los cambios de formato previos.
3. G0 y G-F0 con conteos Surefire/Failsafe reales, sin omisiones MySQL.
4. Registro de fallos previos, pruebas nuevas y limitaciones. No adelantar LSP/ISP,
   propiedad financiera, recuperación, movimiento de paquetes ni JS modules.
