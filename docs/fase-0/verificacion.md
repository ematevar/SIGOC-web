# Verificación de FASE-0

Ref: PR-0.00

## Base y alcance

La rama `fase-0-caracterizacion` parte de
`2157b97c142ae60cb3fcc0848828a54041487a79`. Se agregan inventario,
caracterización y herramientas de comprobación. No se implementan los contratos
LSP/ISP, cambios de propiedad financiera, recuperación P14 ni modularización.

La ejecución inicial con Java 21 dio **63 pruebas Surefire y 3 Failsafe**, sin
fallos, errores u omisiones. Los dos cambios previos de formato en producción
permanecen fuera de los commits de FASE-0.

## Reproducción del cierre

El entorno usado tiene Java 21.0.13.0.2, Maven wrapper 3.10.0, MySQL 8.0.36 y
Docker por TCP local, habilitado explícitamente por el usuario. Ryuk permanece
habilitado. No se ejecutan llamadas ni cargos a una pasarela real.

En PowerShell, ajustando únicamente las rutas de las herramientas locales:

```powershell
$env:JAVA_HOME='C:\Users\emate\.jdks\ms-21.0.13.0.2'
$env:PATH="$env:JAVA_HOME\bin;$env:PATH"
$env:DOCKER_HOST='tcp://127.0.0.1:2375'
$agents='-DargLine=-javaagent:C:\Users\emate\.m2\repository\org\mockito\mockito-core\5.23.0\mockito-core-5.23.0.jar -javaagent:C:\Users\emate\.m2\repository\org\jacoco\org.jacoco.agent\0.8.12\org.jacoco.agent-0.8.12-runtime.jar=destfile=target/jacoco.exec,append=true'
.\mvnw.cmd -B $agents clean verify
if ($LASTEXITCODE -ne 0) { throw 'Fallo Maven' }
python scripts/fase0-gates.py --output target/fase0-gates.json
if ($LASTEXITCODE -ne 0) { throw 'Gate incompleto' }
```

La carga explícita del agente Mockito evita la auto-adjunción por un pipe
restringido del sandbox. Se incluye también JaCoCo para no confundir una prueba
ejecutada con una medición de cobertura ausente o datos antiguos. No se modifica
el `pom.xml` ni se actualizan versiones.

`fase0-gates.py` lee XML Surefire/Failsafe, exige las cinco clases IT MySQL,
rechaza omisiones y contrasta el agregado con `failsafe-summary.xml` para no
aceptar suites residuales de una ejecución parcial. Además ejecuta los siete
tests Node. Usarlo después de `clean verify`, no como sustituto de compilación.

## Qué se caracteriza

| Grupo | Evidencia |
| --- | --- |
| P4/P5 en Java | 10 casos con resultados fijos, corte temporal, desempate por ID y estados heredados. |
| Exportación | CSV con BOM/escape/null, estructura y tipos OOXML, PDF de 140 filas sin truncamiento. |
| Atomicidad real | Fallos inyectados en compra, segundo egreso de planilla y después de guardar ingreso; pago aprobado con IDs cruzados; rechazo confirmado. |
| P14 | Reserva confirmada antes de HTTP, interrupción y nuevo contexto/pool sobre la misma BD; fallo local después de una aprobación sintética; reversión técnica actual. |
| SQL real | Avance actual 38.22, corte Java/SQL 30.44, subtotal 304.40, IGV 54.79 y total 359.19; cuatro asistencias válidas y planilla 400.00. |
| HTTP | 82 mappings reales, 39 permisos, JSON de egresos/planilla/compra/pago, 201, sesión, CSRF y captura pública sin sesión. |
| JS | Arranque de scripts clásicos con DOM mínimo, registro/renderizadores, clave inicial, credenciales/CSRF y respuestas 204/401/422/503. |

Los IT invocan beans reales de `CasosUsoConfig`, sin una transacción del test
que oculte un commit parcial. Los únicos mocks en esos recorridos son la
pasarela sintética y los puntos de inyección de fallo sobre adaptadores reales.
Los contextos nuevos se descartan con `DirtiesContext`, dejando su ciclo de vida
a Spring. El intento de cierre manual se descartó por interferir con la caché.

## Límites de la evidencia

- P14 no queda resuelto: el segundo contexto evidencia que una reserva permanece
  `PENDIENTE_CAPTURA` y el replay se rechaza. No se termina un proceso OS ni se
  afirma reconciliación del proveedor; son fronteras de fallo controladas.
- El retorno actual a `EMITIDO` ante `RuntimeException` se caracteriza sin
  afirmar que pruebe ausencia de un cargo externo. Su evolución pertenece a Fase 2.
- Los tests HTTP usan router, interceptor y serialización reales, con entradas
  de negocio aisladas; la autorización funcional se contrasta con la matriz y
  las pruebas existentes de los casos de uso.
- Node ejecuta los fuentes JS reales con un DOM mínimo, no un navegador visual.
- MySQL es real en contenedores efímeros con DDL de las entidades JPA, como en
  los IT originales; no se certifica un esquema de producción ni se aplican
  migraciones sobre datos de usuario.
- No se detectó un defecto funcional nuevo que exigiera modificar producción.
  Los fallos iniciales de fixtures (columna obligatoria y traducción de excepción)
  se corrigieron antes de comprometer sus pruebas.
- La línea base original ya mostraba un timeout de 30 s al terminar la JVM de
  Failsafe (`kill self fork JVM`), con BUILD SUCCESS y los tres IT aprobados.
  Los tres IT nuevos descartan sus contextos y su ejecución focal termina sin
  ese mensaje. No se atribuye al nuevo código ni se modifica la infraestructura
  de pruebas previa para ocultarlo; se distingue de fallos/errores JUnit.

## Historial deconstruible

Las pruebas unitarias de cada árbol de commit se ejecutan desde una extracción
`git archive`, sin archivos no comprometidos. Las evidencias de cierre y el
historial comprobado se registran en `verificacion.json`. El último commit
agrega documentación y el comprobador, y se vuelve a ejecutar el gate sobre él.
La versión de evidencias no intenta incluir su propio SHA recursivamente.
Las mediciones versionadas identifican el árbol y el alcance comprobados antes
del commit documental; los XML y `target/fase0-gates.json` son la evidencia de
la repetición posterior. No se suman ejecuciones repetidas para inflar conteos.
