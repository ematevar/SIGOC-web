# FASE-4: cierre del reconocimiento facial

## Despliegue

1. Flyway aplica `V5__biometria_asistencia.sql` después de V1–V4; no ejecutar SQL manual ni modificar migraciones anteriores.
2. Descargar los modelos (verificados por SHA-256): `.\scripts\descargar-modelos-faciales.ps1`
   o `sh scripts/descargar-modelos-faciales.sh models/face`. La imagen Docker ya los incluye.
3. Definir las variables:
   - `SIGOC_BIOMETRIA_MOTOR=opencv` (`simulado` solo se permite en el perfil aislado `test`).
   - `SIGOC_BIOMETRIA_CLAVE`: 32 bytes en Base64; sin ella, la biometría responde 503 en cualquier perfil.
   - `SIGOC_BIOMETRIA_MODELOS_DIR` si los modelos no están en `models/face`.
4. Publicar por HTTPS: el navegador solo permite la cámara en HTTPS o `localhost`.

## Rutas y permisos

Registradas en `src/test/resources/fase0/http-routes.txt` y `permissions.txt`.

| Ruta | Permiso | Roles |
|---|---|---|
| `GET /api/empleados/rostros` | `ENROLAR_ROSTRO` | GERENTE, RESIDENTE |
| `POST /api/empleados/{id}/rostro` | `ENROLAR_ROSTRO` | GERENTE, RESIDENTE |
| `DELETE /api/empleados/{id}/rostro` | `ENROLAR_ROSTRO` | GERENTE, RESIDENTE |
| `POST /api/asistencias/facial/retos` | `MARCAR_ASISTENCIA_FACIAL` | RESIDENTE |
| `POST /api/asistencias/facial` | `MARCAR_ASISTENCIA_FACIAL` | RESIDENTE |

## Pruebas de navegador

`scripts/fase4-flujos.cjs` se ejecuta al final de `scripts/fase3-browser.cjs`, dentro del mismo
`NavegadorFase3MySqlIT` (Spring y MySQL reales):

- Enrolamiento con consentimiento, entrada y salida faciales.
- Coincidencia dudosa con confirmación 1:1; rostro desconocido y respaldo manual.
- 360x800 (tarjetas `.table-stack`, objetivos de 44 px, sin desborde), 1366x768 (dos columnas)
  y 2560x1440 (cámara acotada y panel lateral).

La cámara se sustituye por un lienzo con el rostro sintético que entiende el motor simulado.
La coincidencia dudosa se obtiene con un espía del motor en el IT (similitud 0.40); las reglas,
los umbrales y la persistencia son los reales. Estas pruebas no miden la precisión de OpenCV
ni la calibración de umbrales, que requieren cámara y capturas reales de obra.

## Gates

`scripts/fase3-gates.py` exige además los ocho escenarios `fase4_*`, `MigracionBiometriaMySqlIT`
y `MotorFacialOpenCvAdapterTest` sin omisiones. Como no se admiten pruebas omitidas, los modelos
deben estar descargados antes de `clean verify` (CI tiene un paso para ello).

```powershell
.\scripts\descargar-modelos-faciales.ps1
```

```powershell
npm ci --prefix scripts
```

```powershell
.\mvnw.cmd clean verify --batch-mode 2>&1 | Tee-Object -FilePath verify-fase3.log
```

```powershell
python scripts/fase3-gates.py --verify-log verify-fase3.log --output target/fase3-gates.json
```

Capturas generadas: `target/ui-fase4-*.png`.

## Conciliación con main y alcance

La marcación facial usa el mismo bloqueo de obra que el registro manual y el cierre de planilla,
y comparte las validaciones de vigencia laboral y cronograma. V5 exige una sola plantilla activa
por trabajador mediante una identidad generada única, permitiendo bajas históricas.
No se recupera el selector de pagos LEGACY/DURABLE: se conserva el flujo único de main.

La prueba OpenCV verifica carga de modelos y rechazo de imágenes inválidas. Las pruebas de navegador
usan rostros sintéticos: no acreditan precisión biométrica ni resistencia a fotografías o vídeos.
La aceptación con personas reales y la evaluación de suplantación siguen pendientes.
El modelo actual conserva una entrada y una salida por trabajador, obra y fecha.
La pantalla independiente se documenta en `terminal-asistencia.md`.
