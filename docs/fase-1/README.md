# FASE-1: contratos y propiedad de datos

Base: cierre de FASE-0 `f5b07a8`. Ramas locales encadenadas para conservar los prerrequisitos: `refactor/fase1-contratos-lsp`, `refactor/fase1-propiedad-financiera`, `refactor/fase1-guardas-sql`. `main` y los cambios locales anteriores no se modifican. No hay push, merge ni cambios de esquema.

## Contratos conservados

- CompraPort exige multitem. Lista vacia o nula se rechaza antes de escribir; una compra valida conserva cabecera, N detalles e identidad. El caso de uso ya rechazaba las listas vacias: no cambia la respuesta HTTP.
- Material/Obra/Comprobante/Valorizacion exigen lecturas con bloqueo. Los cuatro repositorios JPA y su orden de locks permanecen intactos. Los dobles unitarios explicitan que no prueban bloqueos de BD.
- ProcesarPagoExterno exige TransaccionPort. El ejecutor directo solo existe como fixture de test. SpringTransaccionAdapter conserva REQUIRES_NEW y la politica de commit del rechazo.
- Las busquedas por captura, fechas de rechazo y codigo publico son obligatorias; se conservan las consultas JPA y sus filtros/orden.
- RegistroFinancieroPorOrigen devuelve IDs. Compra y planilla participan en REQUIRED; pago externo lo invoca dentro de su consolidacion corta. El decorador de produccion exige TX de escritura activa y no abre ni confirma una propia. Se conservan las reglas manuales existentes, conceptos, fechas, importes y referencias cruzadas.
- Las tres capacidades de guarda conservan literalmente el SQL anterior. Integration.read realiza una consulta de lectura por guarda; su dependencia de esquema sigue existiendo. El inventario finito de tablas y hashes esta en verificacion.json.

## Verificacion reproducible

Usar Java 21 (`C:/Users/emate/.jdks/ms-21.0.13.0.2`) y `DOCKER_HOST=tcp://127.0.0.1:2375`. Ryuk permanece habilitado. En este entorno Mockito necesita cargar explicitamente su agente; para coverage se carga tambien JaCoCo, sin cambiar pom.xml.

```powershell
$env:JAVA_HOME='C:/Users/emate/.jdks/ms-21.0.13.0.2'
$env:PATH="$env:JAVA_HOME/bin;$env:PATH"
$env:DOCKER_HOST='tcp://127.0.0.1:2375'
$agents='-DargLine=-javaagent:C:/Users/emate/.m2/repository/org/mockito/mockito-core/5.23.0/mockito-core-5.23.0.jar -javaagent:C:/Users/emate/.m2/repository/org/jacoco/org.jacoco.agent/0.8.12/org.jacoco.agent-0.8.12-runtime.jar=destfile=target/jacoco.exec,append=true'
./mvnw.cmd -B $agents clean verify
python scripts/fase1-gates.py --output target/fase1-gates.json
```

El comprobador exige las cinco suites MySQL de FASE-0 y las nuevas ContratosFase1MySqlIT/GuardasSqlMySqlIT, cero fallos/errores/omitidas, coincidencia con failsafe-summary.xml y la regresion JavaScript. Solo se ejecuta despues de terminar clean verify, para no aceptar reportes parciales. Los conteos definitivos posteriores al commit documental se informan en la respuesta final; el documento no se incluye recursivamente en su propia lista de hashes Git.

## Alcance de los gates y limites

G0 verifica compilacion, contexto, fitness y regresion HTTP/JSON/permisos. G1/G2/G3 de esta migracion cubren multitem, locks, TX nuevas, commit de rechazo, rollback en cada frontera de compra/planilla/consolidacion y equivalencia de guardas. Los reportes SQL/rendimiento y las exportaciones de FASE-0 siguen en la suite integral.

La carrera previa asistencia/cierre se conserva como delta explicito segun el plan; ver deltas.md. Por ello no se certifica congelacion concurrente absoluta de asistencias. G4 completo de recuperacion durable pertenece a FASE-2: aqui se conserva la caracterizacion P14, incluido reinicio de contexto/pool, sin afirmar terminacion OS ni implementar reconciliacion o recapturas automaticas. Las pasarelas de las pruebas son sinteticas; las transacciones, locks y persistencia se verifican sobre MySQL 8.0.36 real y efimero.

La linea base ya mostraba el mensaje de Surefire sobre timeout al cerrar una JVM de IT antiguos. Puede reaparecer con BUILD SUCCESS y cero errores JUnit. No se declara que los logs carezcan de advertencias; no se modifica ese ciclo de vida fuera del alcance de este PR.
