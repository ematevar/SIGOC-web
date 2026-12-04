# Terminal de asistencia

Ruta: `/marcar-asistencia`. Título visible: «Marcar asistencia».

Un RESIDENTE inicia sesión en el equipo de la obra y abre esta dirección o el enlace
«Habilitar terminal de asistencia» del panel. Selecciona una obra operable y habilita
el terminal. No se utiliza una URL secreta ni se entregan credenciales al trabajador.
La sesión se rota, se cambia el token CSRF y queda restringida a los endpoints del
terminal. Volver a `/`, `/index` o `/login` redirige a la pantalla de marcación. Al navegar fuera del panel se retira su DOM para no
conservar datos administrativos en el historial. La habilitación avisa a las otras
pestañas del mismo navegador para redirigirlas al terminal; la restricción de APIs
siempre se aplica en el servidor.

La autorización vincula la sesión del navegador con una obra durante un máximo de
ocho horas; conserva el vencimiento por inactividad. No constituye autenticación
de hardware ni un registro permanente de dispositivos. Borrar las cookies, cerrar
la sesión, reiniciar el servidor o perder la autorización exige habilitar de nuevo.
El usuario autorizador se revalida contra BD en cada petición; su baja o cambio de
rol invalida la sesión. No usar el mismo navegador para tareas administrativas
mientras esté habilitado como terminal.

El trabajador selecciona entrada o salida. El único método habilitado es facial.
El servidor fija la obra y su reloj determina la marca. El reto es de un solo uso,
está vinculado a la sesión del terminal y tiene el plazo biométrico de 45 segundos.
Los campos enviados por el cliente no pueden cambiar la obra ni habilitar una
confirmación 1:1. Ante coincidencia dudosa, se solicita revisión del residente sin
registrar asistencia. Las correcciones manuales se realizan fuera del terminal.

Tras cada intento se apaga la cámara. El mensaje con el nombre se elimina a los
diez segundos. Al cerrar el terminal se invalida toda la sesión, se detiene la cámara
y se registra el cierre en auditoría. La activación también deja evento de auditoría.
El vencimiento absoluto se comprueba en el servidor; la pantalla lo refleja sin
ampliar el plazo.

## Requisitos y límites de esta etapa

- HTTPS y cookies seguras; modelos OpenCV descargados y verificados por SHA-256.
- Clave privada de 32 bytes Base64 en `SIGOC_BIOMETRIA_CLAVE`, conservada entre reinicios.
  Sin ella la biometría no cifra ni descifra. No se utiliza una clave conocida de desarrollo.
- Flyway V1–V5 y permisos SELECT/INSERT/UPDATE en `plantilla_facial` para el usuario aplicativo.
  El script de aprovisionamiento sirve para cuentas nuevas; actualizar los grants de
  instalaciones existentes mediante su procedimiento de administración.
- Una instancia de aplicación: las sesiones y retos actuales residen en memoria.
- Una entrada y una salida por trabajador, obra y fecha. Marcaciones múltiples y
  jornadas nocturnas siguen pendientes y no alteran la planilla por días/jornal.
- La autorización usa la facultad actual del RESIDENTE de seleccionar obra; no introduce
  asignaciones de trabajadores o residentes a obras que aún no existen en el dominio.
- Las pruebas sintéticas no sustituyen la validación con personas ni la evaluación
  de suplantación mediante fotografías y reproducciones. No certificar biometría
  productiva hasta cerrar esa aceptación.

## Verificación

`TerminalAsistenciaSeguridadTest` comprueba sesión, CSRF, rotación, vencimiento,
restricción de APIs, fijación de obra, ausencia de confirmación desde el terminal,
consumo único de reto e invalidación al cerrar. `MigracionBiometriaMySqlIT` prueba
el upgrade V4→V5 con datos y la restricción de plantilla activa. El escenario de
navegador `fase4_terminal_autorizado_obra_aislada_y_cierre` recorre habilitación,
entrada, salida, acceso denegado a otras APIs, redirección y cierre, con capturas
en 1366×768 y 360×800. Ejecutar `./mvnw.cmd clean verify` y después los gates G0–G7.
