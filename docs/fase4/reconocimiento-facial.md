# FASE-4: cierre del reconocimiento facial

## Despliegue

1. Aplicar `sql/sigoc_web_migracion_v5_biometria.sql` antes de arrancar esta versión (aditiva y repetible).
2. Descargar los modelos (verificados por SHA-256): `.\scripts\descargar-modelos-faciales.ps1`
   o `sh scripts/descargar-modelos-faciales.sh models/face`. La imagen Docker ya los incluye.
3. Definir las variables:
   - `SIGOC_BIOMETRIA_MOTOR=opencv` (`simulado` está prohibido en `prod`).
   - `SIGOC_BIOMETRIA_CLAVE`: 32 bytes en Base64; sin ella, en `prod`, la biometría responde 503.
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
