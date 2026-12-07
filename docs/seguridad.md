# Seguridad de SIGOC

Esta entrega conserva el monolito modular y las transacciones locales de
Cobranza/Finanzas. La revisión parte de los 17 grupos del informe Aikido; las
etiquetas del escáner se contrastaron con el código, las migraciones y pruebas.
La ejecución de las verificaciones no modifica el panel de Aikido ni sustituye
un nuevo análisis de la rama publicada.

## Seguimiento de los 17 grupos

| ID Aikido | Hallazgo | Tratamiento |
| --- | --- | --- |
| 66321526 | Montajes HTML/SVG | Las vistas montan fragmentos sanitizados con DOMPurify; CAPTCHA construido con DOM. Pruebas XSS en navegador real y prueba de integridad del archivo servido. |
| 66349422 | Cuenta privilegiada compartida en SQL | El fixture requiere hashes suministrados por el operador; no hay contraseña predefinida ni cuentas automáticas en Flyway. |
| 66349369 | Transporte sensible | HTTPS/Secure también en `local`; sin excepción de cookie insegura. Rechazo HTTP antes de procesar credenciales o tarjetas; límites en campos de entrada. |
| 66321390 | Contenedor root | Usuario/grupo 10001 y JAR con permisos de lectura; Java recibe SIGTERM mediante `exec`. |
| 66349423 | Once reglas de negocio | Controles desglosados abajo: vínculo de orden, concurrencia, cierre, fechas y expiración. |
| 66321439 | CVE-2026-59398 | BOM completo de Spring Framework fijado en 7.0.11. |
| 66349370 | Integridad del wrapper | SHA-256 de la distribución Maven, calculado tras comprobar el SHA-512 oficial; descarga con caché nueva verificada. |
| 66349768 | Agotamiento de recursos | Límites por IP/ventana, intentos por origen, orden acreditada antes de reservar y lote de asistencia de hasta 200 filas. |
| 66349767 | Orden externa excesiva | Validación de formato y máximo 64 caracteres en DTO y aplicación antes de persistir/reservar. |
| 66349398 | Acceso indebido | Detalle/PDF impago expirado denegados; listados de avances con padres activos; catálogo de roles sólo ADMIN. |
| 66349775 | Host en callbacks | Origen configurado mediante APP_BASE_URL, independiente de Host/X-Forwarded-Host. |
| 66321513 | Contraseña histórica | Requiere rotación coordinada de la cuenta compartida; no se declara resuelta mediante cambios de código. |
| 66321393 | Credenciales checkout | `persist-credentials: false` en ambos workflows. |
| 66349772 | Incrementos de login concurrentes | UPSERT atómico y pruebas concurrentes reales; sin lectura-modificación-escritura vulnerable. |
| 66321515 | Supuestos secretos baseline.json | Son SHA-256 de fuentes DTO en `dto_source_hashes`, no credenciales. Documentar falso positivo en Aikido. |
| 66349381 | Marcadores Sonar no confiables | Autor bot verificado o permisos de mantenimiento/escritura comprobados; marcador único y formato restringido. Fallo de comprobación no acredita el marcador. |
| 66349766 | Enumeración por tiempo | Verificación de hash también para usuario inexistente, respuesta de credenciales genérica y límite de solicitudes. |

## Reglas de negocio y concurrencia

1. La creación de orden PayPal incluye referencia e importe firmados mediante
   HMAC-SHA256 con separación de contexto. Antes de reservar, se consulta la
   orden al proveedor con credenciales de servidor y se comprueban identidad,
   referencia, firma, moneda, importe y aprobación. Una orden ajena, manipulada
   o sin aprobar no deja el comprobante bloqueado. La cotización se vuelve a
   comprobar dentro de la transacción de reserva. Órdenes anteriores sin firma
   deben generarse nuevamente desde el enlace vigente.
2. La asistencia activa sigue siendo única por trabajador, obra y fecha. V3
   ya protege esa identidad con columna generada condicional e índice único,
   sin impedir múltiples bajas históricas. No se introduce una restricción
   global que cambie esa regla de negocio.
3. La fecha de asistencia respeta ingreso laboral y cronograma de obra.
4. Bajas de partida y de material presupuestado exigen obra operable.
5. Existe un solo procesador externo. Reserva una tentativa antes del HTTP,
   persiste su resultado y consolida pago/ingreso 1:1. Ante incertidumbre conserva
   PENDIENTE_CAPTURA y exige evidencia; no repite el cargo para averiguar su estado.
6. Escrituras de avances se serializan por obra y consultan el último avance
   mediante lectura actual con bloqueo en la transacción de escritura.
7. Registro de asistencia y cierre de planilla comparten el lock de obra. Si la
   asistencia confirma primero, el cierre la incluye; si el cierre confirma
   primero, la asistencia posterior se rechaza. La prueba que caracterizaba el
   fallo anterior fue sustituida por una regresión que exige ese resultado.
8. Alta/edición de partidas serializa por obra la suma de pesos; nunca supera
   el 100 % en las escrituras concurrentes probadas.
9. El egreso espera el lock del cierre de obra y vuelve a validar operabilidad.
10. Replays públicos DURABLE comprueban vencimiento; la resolución interna
    supervisada conserva su función después del vencimiento. No se recaptura
    para consultar o resolver una operación.
11. RN-22 limita el acumulado neto, sin IGV, al presupuesto contractual. Se
    elimina la tolerancia anterior de cinco céntimos. El IGV se presenta por
    separado y no se confunde con sobrepasar el presupuesto neto.

V4 añade `pago.clave_origen` e índice de consulta; V1, V2 y V3 no se reescriben.
La clave del origen HTTP deriva de sesión y conexión, sin guardar el ID de
sesión en claro ni confiar en cabeceras libres. Los rechazos de un navegador
no bloquean a todos los portadores del enlace. Los registros anteriores se
conservan como INTERNO; no se inventa un origen histórico.

El límite de recursos por IP se aplica antes del procesamiento: 120 solicitudes
de autenticación/CAPTCHA por minuto y 60 públicas por minuto, con memoria
acotada. Es un límite por instancia; un despliegue con varias instancias debe
añadir el control compartido en su gateway. No es una garantía contra un DDoS
distribuido. Los contadores de fallos de login permanecen en MySQL y se
particionan por usuario y origen, evitando el bloqueo global de la cuenta.

## Frontend y dependencia sanitizadora

`core/dom-seguro.js` es el punto de montaje de plantillas. DOMPurify 3.5.1 genera
fragmentos antes de incorporarlos al DOM vivo; se prohíben elementos/atributos
peligrosos y se mantienen los contextos de tablas y SVG. El escape contextual
existente se conserva como defensa adicional.

La distribución ES y la licencia están en `core/vendor/`; la versión y la
integridad del paquete se fijan en `scripts/package-lock.json`. Al actualizar,
copiar desde el paquete instalado `dist/purify.es.mjs` y LICENSE a esos archivos
y ejecutar `fase3-seguridad-dom.test.cjs`. Esa prueba detecta diferencias entre
el paquete fijado y el archivo que sirve la aplicación. No se descarga código
de un CDN en el navegador del usuario.

El DOM mínimo de las pruebas de navegación usa un doble explícito del montaje;
la verificación XSS ejecuta el sanitizador real en un navegador, incluyendo
cargas HTML/SVG, URLs ejecutables y casos de mutación del parser. No se utiliza
ese doble como prueba de seguridad. Los 401 concurrentes notifican una sola
expiración por página para evitar navegaciones simultáneas al login.

## Local, HTTPS y proxy

Compose selecciona `seguro` por defecto, publica únicamente en 127.0.0.1 y
termina TLS en Tomcat. El perfil `local` también exige HTTPS y mantiene Secure,
HttpOnly y SameSite=Lax. Sólo los servidores aislados del test permiten HTTP;
un IT separado arranca TLS real, valida el certificado y verifica la cookie.
Usa tarjetas de prueba en el endpoint de simulación; no introduzcas tarjetas reales.

```powershell
# Configura APP_BASE_URL=https://localhost:8080 en .env
.\scripts\preparar-tls-local.ps1
docker compose config --quiet
docker compose up --build -d
docker compose logs -f web
```

El script requiere Java 21 y genera un PKCS12 con contraseña aleatoria fuera de
Git en `.local/tls/`. No sobrescribe un directorio existente. El contenedor
monta ese directorio sólo para lectura y carga la contraseña mediante configtree,
sin ponerla en argumentos, imagen ni YAML. El certificado autofirmado sirve
sólo para desarrollo: en producción reemplázalo por un certificado de una CA
válido para el dominio, con renovación y secretos gestionados. No se instala
automáticamente ninguna CA ni se desactiva la validación TLS de los clientes.

Configura APP_BASE_URL con el origen público real. Si cambias WEB_PORT,
actualiza también APP_BASE_URL. Para TLS directo, configura el certificado y
las propiedades SSL del servidor. Para un proxy TLS, selecciona `seguro`, usa
APP_BASE_URL con HTTPS y configura `server.forward-headers-strategy=native`
con `server.tomcat.remoteip.internal-proxies` restringido a los proxies reales.
El proxy debe sustituir las cabeceras entrantes y el backend debe ser accesible
sólo desde ese proxy. No uses una expresión que confíe en cualquier IP.

Por defecto la aplicación no interpreta cabeceras forwarded. El perfil seguro
rechaza HTTP salvo el health mínimo. No basta con declarar una URL HTTPS en un
texto para certificar TLS: certificado, red y proxy deben validarse en el
despliegue elegido. Las pruebas locales no certifican un proxy externo.

## Cuenta MySQL compartida y secreto histórico

La contraseña que figuró en el historial fue rotada en el servidor en diciembre
de 2026. Siguen pendientes las cuentas exclusivas con privilegios mínimos: la
aplicación no debe conectarse como `root`. La configuración privada vive en
`.env`, nunca en Git.

Para completar la separación de cuentas, coordina a los consumidores:

1. Identificar las aplicaciones y personas que la utilizan y acordar el corte.
2. Preparar credenciales exclusivas de SIGOC con el script
   `sql/admin/aprovisionar_usuarios.sql`: migrador DDL separado de aplicación
   DML, auditoría SELECT/INSERT. El script se niega a sobrescribir usuarios
   existentes; no borres cuentas para forzar su ejecución.
3. Actualizar la configuración privada de cada consumidor y comprobar su
   conexión. Las contraseñas se suministran por el gestor de secretos o entorno,
   nunca por Git ni en argumentos visibles del proceso.
4. Rotar/revocar la credencial expuesta y revisar las conexiones existentes en
   una ventana coordinada. Crear otra cuenta sin revocar la expuesta no cierra
   el incidente. Validar también TLS y restricciones de red del servidor MySQL.
5. Volver a analizar la rama publicada y actualizar los estados en Aikido. Una
   eventual limpieza del historial debe coordinarse con el equipo; no sustituye
   a invalidar la contraseña expuesta.

La remediación de código no cambia la contraseña compartida ni la configuración
de otros proyectos. La evidencia privada de la revisión no se versiona.

## Verificación reproducible

Con Java 21, Docker, Node y el navegador de Playwright preparados:

```powershell
npm ci --prefix scripts
./mvnw.cmd -B clean verify *> verify-seguridad.log
python scripts/fase3-gates.py --verify-log verify-seguridad.log --output target/seguridad-gates.json
```

El verificador ejecuta también las pruebas JavaScript. Los IT utilizan MySQL
8.0.36 efímero con Flyway y JPA validate. Los procesos de caída/reinicio y pools
se comprueban; un manifiesto histórico no se usa como evidencia de ejecución.
Las pruebas PayPal usan HTTP simulado, sin cargos ni credenciales del usuario.

Los archivos de evidencia y los resultados por bloque se entregan fuera del
repositorio. El estado de CI remoto se conoce después de publicar la rama.

Las [marcaciones de refrigerio y reingreso](pendientes/marcaciones-asistencia.md)
quedan como siguiente cambio por decisión del usuario; esta entrega no las
presenta como funcionalidad existente.

Referencias: [aviso oficial de Spring CVE-2026-59398](https://spring.io/security/cve-2026-59398/),
[DOMPurify](https://github.com/cure53/DOMPurify),
[variables de Compose](https://docs.docker.com/compose/how-tos/environment-variables/variable-interpolation/).

## Revisión contextual de SonarCloud del PR 25

Los cuatro avisos S2077 en `TransicionBaseDatos` se revisaron con autorización
expresa del propietario. Las tablas proceden de ORDEN constante, las columnas
de metadatos contrastados con el contrato legacy, y cada identificador pasa por
la expresión `[A-Za-z][A-Za-z0-9_]{0,63}` y se encierra entre backticks. No se
concatena SQL libre del usuario. La copia por BD sombra se prueba con MySQL real.
Se registran como falsos positivos con justificación; la regla sigue activa.

El aviso de CAPTCHA se corrigió con bytes PNG verificados y una URL Blob de
tipo fijo; el navegador prueba tanto la imagen válida como cargas ejecutables.
El aviso de cookie local se corrige en configuración: Secure=true y TLS, sin
aceptación de riesgo ni supresión. Los resultados completos están en el CI del PR.

## Flujo único de captura

El selector LEGACY/DURABLE y la segunda implementación fueron retirados. La
base de pruebas no tiene capturas históricas que migrar. No se elimina ninguna
migración Flyway ni se vacía una base para cambiar de procesador.

El arranque verifica siempre las tablas e índices de tentativa. Una propiedad
antigua `sigoc.pago.modo-captura` causa error explícito; eliminarla del entorno.
`PAGO_CAPTURAS_HABILITADAS=false` suspende nuevas órdenes y nuevas capturas;
las tentativas existentes pueden consultarse, resolverse y consolidarse sin
recapturar. Esta suspensión no introduce otra implementación de pagos.

La recuperación está disponible mediante API autenticada con el permiso
PROCESAR_PAGO (CONTADOR), sesión revalidada, CSRF y evidencia de hasta 2 MB.
Se conserva auditoría y versión esperada. No se añadió una pantalla de gestión;
el contrato HTTP y el procedimiento están en el runbook actualizado.

## Cabeceras, secretos y dependencias

`CabecerasSeguridadFilter` envía en todas las respuestas Content-Security-Policy,
`X-Content-Type-Options`, `X-Frame-Options`, `Referrer-Policy` y `Permissions-Policy`;
las rutas `/api/**` añaden `Cache-Control: no-store`. HSTS sólo se envía por HTTPS con
el perfil `prod` (`sigoc.web.hsts-segundos`). Los scripts deben servirse como archivos
del propio origen: la política bloquea scripts y manejadores en línea. Los estilos en
línea permanecen permitidos porque las vistas usan atributos `style`.

El flujo `seguridad.yml` busca secretos con gitleaks en cada push y pull request.
Para revisar antes de cada commit, instala gitleaks y activa el hook una vez por clon:

```powershell
winget install Gitleaks.Gitleaks
git config core.hooksPath .githooks
```

Dependabot (`.github/dependabot.yml`) propone actualizaciones semanales de Maven, npm,
GitHub Actions y Docker cuando el archivo está en la rama principal.

## Microservicios de IA y notificaciones

- Ambos exigen una clave interna (`X-Api-Key`), no publican puertos en Compose y corren sin root.
  SIGOC solo les envía la clave por HTTPS, salvo en localhost o en la red interna de contenedores.
- La llave de Gemini y el token de Telegram viven solo en el `.env` de su microservicio.
- La factura se envía a Google para leerla; la pantalla lo avisa. No se guarda en SIGOC.
- Lecturas con IA y acciones de Telegram: 10 solicitudes por minuto y origen.
- Vínculo de Telegram: el destinatario sale de la sesión; el enlace es de un solo uso, vence en
  10 minutos y solo se guarda su hash. Se rechazan grupos y se envía texto plano.
- Los avisos no incluyen montos ni datos personales; salen de SIGOC hacia Telegram.
- La URL de la API de Telegram contiene el token: el adaptador nunca registra la excepción original.

## Reportes inteligentes y API externa

- `ms-analitica` exige `X-Api-Key`, no publica puertos, corre sin root, no tiene base de datos
  y recibe solo identificadores y números (sin nombres ni DNI).
- Los reportes requieren el permiso de reportes (GERENTE y CONTADOR), solo leen y tienen un
  límite de 30 solicitudes por minuto y origen.
- A Open-Meteo solo se envía el nombre de una ciudad y sus coordenadas, nunca la dirección
  completa. La URL base es fija por configuración; si falla, el reporte sigue sin clima.
- Los resultados son orientativos: no deben usarse solos para decidir sobre una persona.
