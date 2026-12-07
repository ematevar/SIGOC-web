# Operación de SIGOC y sus servicios

## Verificación obligatoria antes del merge

`CI integral` depende de la compilación y los gates G0–G7 del sistema principal, de las
pruebas completas de los tres servicios y del ensayo Docker. Una dependencia cancelada,
omitida o fallida hace fallar ese control. El análisis de secretos es un control separado.
CI integral, secretos y SonarCloud deben ser requeridos por la protección de `main`;
el archivo de workflow por sí solo no impide que alguien fusione un PR. No usar un bypass
para cerrar una entrega.

En SonarCloud, Administración > General settings > Languages > SQL, el parámetro
`sonar.plsql.file.suffixes` del proyecto debe ser `pks,tab,pkb`. El valor predeterminado
incluye `sql` y aplica reglas de Oracle a las migraciones MySQL y H2 de SIGOC. Este ajuste
no desactiva reglas de Java ni clasifica avisos como falsos positivos. Las migraciones se
verifican con Flyway y pruebas reales de MySQL/H2; Sonar no debe presentarse como analizador
de esos dialectos. Conservar este ajuste al recrear o trasladar el proyecto de SonarCloud.

En Windows, con Java 21, Node y Docker disponibles:

```powershell
$env:DOCKER_HOST = 'tcp://127.0.0.1:2375'
./scripts/descargar-modelos-faciales.ps1
npm ci --prefix scripts
Push-Location scripts
npx playwright install chromium
Pop-Location
./mvnw.cmd clean verify
python scripts/fase3-gates.py --verify-log RUTA_DEL_LOG --output target/fase3-gates.json
```

Guardar la salida de `verify` en `RUTA_DEL_LOG`. No definir claves, tokens ni URLs de una
base real para estas pruebas. Los IT crean sus propias bases de MySQL. Repetir `clean verify`
en `ms-inteligencia`, `ms-notificaciones` y `ms-analitica`, y comprobar sus reportes con
`python scripts/operaciones/verificar-pruebas.py NOMBRE_DEL_SERVICIO`.

El ensayo reproducible es:

```powershell
python scripts/operaciones/ensayo-docker.py
```

Crea un proyecto Compose con nombre aleatorio, cinco contenedores, base y volúmenes propios,
TLS temporal y claves sintéticas; no carga `.env` ni contacta a Gemini, Telegram o clima.
Comprueba salud, HTTPS con validación de certificado, métricas privadas, el contrato de
analítica, respaldo cifrado, rechazo de alteraciones, restauración y reversión del volumen.
Limpia sus contenedores, red y volúmenes en `finally`. Deja únicamente imágenes/caché de
construcción y evidencia depurada en `target/ensayo-operativo.{json,log}`. El informe solo
se aprueba si también se confirmó la limpieza. Si se mata el ejecutor o el daemon deja de
responder, localizar el proyecto exacto del informe antes de limpiar: nunca usar `prune`
ni eliminar recursos por prefijos amplios.

## Diagnóstico y alertas

| Señal | Comprobación | Acción |
|---|---|---|
| Contenedor no saludable | `docker compose ps` y `/actuator/health` | Revisar primero configuración, conectividad y logs del servicio afectado |
| Entradas Telegram detenidas | Salud `DOWN`, entradas fallidas o antigüedad mayor de 300 s | Seguir la recuperación de la bandeja en `ms-notificaciones/README.md`; no saltar `/stop` |
| Avisos agotados | Métrica `sigoc.notificaciones.envios`, etiqueta `estado:FALLIDO`, mayor que cero | Distinguir entrega desconocida de rechazo confirmado antes de reenviar |
| Cola creciente | Más de 100 pendientes o entradas con más de 300 s | Revisar proveedor, capacidad y volumen; ajustar el umbral con evidencia |
| Clima caído | Log de pausa, reporte `Sin datos` | Esperar recuperación automática; no convertir ausencia en certeza de buen clima |
| Modelo no disponible | Error controlado o `Sin resultado` | Revisar servicio y contrato; no asumir riesgo bajo |

Las métricas de notificaciones solo exponen cantidades y tiempos. No usan identificadores
de personas o mensajes como etiquetas. `/actuator/metrics` exige la clave interna; no
publicar el puerto del servicio para facilitar el monitoreo. Un monitor autorizado puede
usar `scripts/operaciones/comprobar-colas.py`, con `NOTIFICACIONES_CLAVE_INTERNA` desde su
almacén privado: salida 0 saludable, 1 umbral excedido y 2 consulta fallida. Ejecutarlo desde
la red interna o por un túnel autorizado. El umbral es configurable; no es un SLA acreditado.

Los healthchecks de Docker comprueban HTTP real. `web` valida el certificado local cuando
TLS está configurado; no usa `curl -k`. El estado `unhealthy` necesita atención: la política
`restart` no reinicia automáticamente un contenedor solo por estar no saludable. Conectar
los códigos de salida del monitor al sistema de alertas del entorno; este repositorio no
configura un canal ni envía avisos a personas sin autorización.

Los logs no deben incluir cuerpos de facturas, imágenes, chats, tokens, claves ni cabeceras
de autenticación. Conservar solo IDs técnicos de correlación, tipos de error y códigos HTTP.
Los logs y respaldos del ensayo tampoco se versionan.

## Respaldo y recuperación de notificaciones

H2 es privado de `ms-notificaciones`. Solo admite una instancia activa por bot y volumen.
Hacer un respaldo diario y antes de actualizar el servicio; copiarlo a un almacenamiento
cifrado externo con control de acceso y retención definida por el equipo. Mantener la clave
fuera del repositorio y separada del respaldo. Un archivo local no protege frente a pérdida
del equipo. Los objetivos propuestos son RPO de 24 h y RTO de 30 min, sujetos a un simulacro
en la infraestructura final; el ensayo local no acredita esos tiempos en producción.

Preparar una clave aleatoria de 32 bytes en Base64 en el almacén privado y exponerla solo
al proceso de respaldo como `SIGOC_BACKUP_KEY`. No pasarla por argumento ni pegarla en chat.
El ejecutor requiere PowerShell 7 y Docker. Sobre el proyecto elegido explícitamente:

```powershell
./scripts/operaciones/respaldo-notificaciones.ps1 -Accion Crear `
  -ComposeFile compose.yaml -Proyecto sigoc-local -Archivo RUTA_PRIVADA/notificaciones.sigocbak
```

Detiene limpiamente solo ese servicio, copia H2 en frío y crea un sobre AES-256-GCM con
nonce aleatorio, autenticación y manifiesto de imagen y SHA-256. Reinicia el origen si estaba
corriendo y elimina los temporales privados. No sobrescribe un archivo existente. La
implementación limita el paquete comprimido a 256 MiB porque cifra en memoria. Si se supera,
no ampliar ese límite sin revisar memoria: usar un sistema de respaldo en streaming auditado
o migrar la persistencia a un motor con respaldo administrado. Los dumps de MySQL y las
claves biométricas tienen un procedimiento separado y no están incluidos en este archivo.

Para restaurar:

```powershell
./scripts/operaciones/respaldo-notificaciones.ps1 -Accion Restaurar `
  -Archivo RUTA_PRIVADA/notificaciones.sigocbak -NuevoVolumen sigoc-notificaciones-recuperado
```

Se autentica y verifica el archivo antes de crear un volumen. El nombre debe ser nuevo;
se rechaza una restauración sobre un volumen existente. Se usa la imagen exacta registrada,
que debe seguir disponible localmente, y se restituyen permisos del usuario 10001. El
servicio original no se cambia automáticamente: detenerlo, apuntar el montaje `/app/data`
al volumen restaurado y arrancar **una sola instancia**. Comprobar salud, contadores,
vínculos y pendientes con el operador responsable. Conservar el volumen original hasta
aceptar la recuperación. Un enlace `/start` vencido debe regenerarse, no extenderse.

## Actualización y reversión

1. Registrar los IDs/digests de las cuatro imágenes actualmente desplegadas, la versión
   Flyway, la referencia del código, la configuración y la ubicación del respaldo. Preservar
   claves biométricas y de respaldo en su almacén; perderlas impide recuperar sus datos.
2. Hacer respaldo en frío de notificaciones y respaldo consistente de MySQL mediante el
   procedimiento autorizado del entorno. Probar una restauración aislada antes de cambiar
   una base con datos reales. El ensayo Docker solo valida la recuperación de H2 con datos
   sintéticos; no acredita recuperación de la base MySQL de producción.
3. Desplegar imágenes inmutables aprobadas y comprobar salud y métricas. Para las migraciones
   actuales, Flyway aplica cambios aditivos; no editar migraciones ya aplicadas ni ejecutar
   `clean`, `baseline` o SQL inverso como rollback automático.
4. Si falla una integración opcional, deshabilitar su URL en SIGOC y conservar sus datos.
   Revertir imágenes solo cuando sus contratos y esquemas sean compatibles. Si hay una
   bandeja durable pendiente, **no volver al receptor antiguo sin bandeja**: suspender
   recepción/despacho y corregir hacia adelante, o usar una versión compatible. No borrar
   el cursor ni la cola para aparentar recuperación.
5. Para revertir una restauración de H2, detener notificaciones, volver al volumen original
   conservado y arrancar una única instancia. Revisar mensajes ya enviados durante el ensayo
   o recuperación: una confirmación perdida puede causar duplicados informativos.
6. Verificar cierre de pools y clientes, salud, ausencia de procesos de la versión anterior
   y eventos pendientes. Registrar resultado, responsable, imágenes, respaldo y discrepancias
   en el acta de la operación. Escalar discrepancias financieras al responsable del runbook
   de cobranza; Telegram y sus reintentos nunca son evidencia suficiente de un pago.
