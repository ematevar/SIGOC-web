# SIGOC Web — Sistema de Gestión y Control de Obras Civiles

Aplicación web en **Spring Boot 4.1.2 (Java 21)** implementada bajo **Arquitectura Hexagonal** (Puertos y Adaptadores) para gestión integral de obras civiles, recursos, planillas, valorizaciones, comprobantes internos y cobranza en línea.

## Proyecto académico

Universidad Privada de Tacna · Escuela Profesional de Ingeniería de Sistemas
Curso: **Diseño y Arquitectura de Software** (2026-II)
Docentes: Natividad Quispe Cáceres · Elard Ricardo Rodríguez Marca

| Integrante | Rol en el proyecto |
|---|---|
| Emanuel Felipe José Atencio Vargas | Arquitecto de Software / Líder |
| Milagros del Rosario Mendoza Valdivia | Analista de Requerimientos / QA |
| Ariana Lucero Neciosup Vargas | Modelado de Datos / Finanzas |
| Nayeli Daniela Quispe Cancapa | Diseño de UI/UX y Procesos |

## Qué se puede hacer en el sistema

| Área | Funciones |
|---|---|
| Obras | Partidas, cronograma Gantt, avance y control gerencial (EVM) |
| Abastecimiento | Proveedores, compras, stock y consumo de materiales |
| Personal | Planillas, asistencia y reconocimiento facial |
| Cobranza y finanzas | Valorizaciones, comprobantes, pago en línea, ingresos y egresos |
| Seguridad | Cinco roles (Administrador, Gerente, Residente, Almacenero, Contador) y auditoría |

## Documentación

- [Decisiones de arquitectura (ADR)](docs/adr/README.md)
- [Seguridad](docs/seguridad.md)
- [Control gerencial de obra](docs/control-gerencial-obra.md)
- [Cronograma de partidas](docs/cronograma-partidas.md)
- [Instalación de la base de datos con Flyway](docs/instalacion-flyway.md)

## Arquitectura Hexagonal

```text
com.sigoc.sigoc_web
├── bootstrap                    # Arranque, cableado y transacciones locales
├── modules
│   ├── identidad
│   ├── obras
│   ├── abastecimiento
│   ├── personal
│   ├── finanzas
│   └── cobranza                 # Cada modulo: api / domain / application / infrastructure
├── support                      # Clientes, auditoria y autorizacion
├── integration/read             # Composicion de contratos entre propietarios
├── read/reportes                # Modelo de lectura del monolito
└── shared/kernel                # Tipos y contratos compartidos minimos
```

SIGOC es un **monolito modular**. Las fronteras de datos y la extraccion futura
estan documentadas en [ADR-007](docs/adr/ADR-007-fronteras-datos-y-extraccion.md) (índice en [docs/adr](docs/adr/README.md)).
Las decisiones de snapshots y normalizacion estan en
[arquitectura de datos](docs/arquitectura-datos-normalizacion.md).


## Módulos y Requisitos (SRS / SAD)

| Módulo | Requisitos | Casos de Uso / Endpoints |
|---|---|---|
| Seguridad y Usuarios | RF-01, RF-02, RNF-06, RNF-07 | Login con CAPTCHA de un solo uso, PBKDF2-SHA256 (`PBKDF2$600000$...`), bloqueo tras 5 intentos fallidos, cambio obligatorio de clave inicial, revalidación de sesión contra BD + CSRF y CRUD de usuarios con roles `ADMIN`, `GERENTE`, `RESIDENTE`, `ALMACENERO`, `CONTADOR` (`/api/auth`, `/api/usuarios`, `/api/roles`) |
| Obras, Partidas y Clientes | RF-03, RF-04 | CRUD Obras con FK `id_cliente`, inmutabilidad de obras finalizadas, Partidas por obra con validación de suma de pesos ≤ 100%, bloqueo de edición de obra/unidad con movimientos y asignación de materiales presupuestados (`/api/obras`, `/api/partidas`, `/api/clientes`) |
| Avances Físicos | RF-05 | Registro de avances por partida y cálculo ponderado acumulado sobre peso presupuestal (`/api/avances`) |
| Materiales, Proveedores, Compras y Consumos | RF-06, RF-07, RF-08, RF-09 | Catálogo con alertas de stock mínimo, compras multi-ítem por comprobante con egreso automático `Material`, consumos con bloqueo pesimista de stock (`/api/materiales`, `/api/proveedores`, `/api/compras`, `/api/consumos`) |
| Personal, Asistencia y Producción | RF-10, RF-11, RF-12 | Empleados, asistencia individual y matriz en lote por obra/fecha (`/api/asistencias/lote`), producción (`/api/empleados`, `/api/asistencias`, `/api/produccion`) |
| Finanzas y Planillas | RF-13, RF-14, RF-15 | Ingresos en rango planificado, previsualización y cierre inmutable de planilla sin solapamientos ni exclusión indebida de retirados (`/api/finanzas/**`) |
| Valorizaciones, CV01 PDF, Enlace 72h y Pasarelas | RF-18..RF-21 | Valorización automática por rango de fechas y avance físico acumulado, comprobante interno `CV01-XXXXXX` PDF (`Sin valor tributario SUNAT`), enlace público 72h (`/pago/{codigoPago}`), tarjeta simulada Visa/Mastercard (Luhn + rechazo prueba `0002`), PayPal REST v2 Sandbox (`USD`) con tipo de cambio (`/api/tipo-cambio`) e ingreso automático 1:1 (`/api/valorizaciones`, `/api/pagos`, `/api/public/pagos`) |
| Reportes Gerenciales | RF-16, RF-22 | Curva S, Consumo real vs. presupuestado, Productividad personal, Financiero y Valorizaciones/Cobranzas con gráficos SVG en los 5 reportes y exportación completa **PDF 1.4 (OpenPDF)**, **Excel (.xlsx)** y **CSV UTF-8** (`/api/reportes`, `/api/reportes/exportar`) |

## Control y decisión gerencial en obra

El inicio de GERENTE integra EVM (PV, EV, AC, SPI, CPI y EAC), proyección de
partidas críticas y necesidades de compra según stock. El plan se calcula por
fechas y pesos de partidas. CONTADOR puede imputar egresos sin duplicarlos y
GERENTE autoriza límites de sobreconsumo con vigencia y auditoría. ECharts y las
fuentes se sirven localmente, sin CDN.

Consulta [las fórmulas, reglas, endpoints y límites del control gerencial](docs/control-gerencial-obra.md).
Las migraciones V7–V9 son aditivas. `FACTOR_CARGA_SOCIAL` configura el factor
aplicado a planilla para EVM (2.10 por defecto).

## Cronograma Gantt de partidas

En **Avances**, selecciona una obra para consultar su cronograma por semanas o
meses. GERENTE y RESIDENTE pueden asignar fechas a las partidas; cada cambio
queda auditado. El visor distingue partidas vencidas, próximas a vencer,
completadas y sin programar. El avance físico se presenta por separado del plazo.

La migración aditiva V6 conserva las partidas existentes sin fechas inventadas.
Consulta [las reglas y pruebas del cronograma](docs/cronograma-partidas.md).

## Base de Datos y Variables de Entorno (MySQL 8)

El esquema vigente se instala exclusivamente con Flyway desde `src/main/resources/db/migration`.
Hibernate usa `ddl-auto=validate`. Los SQL anteriores se conservan como historia y los
fixtures destructivos están separados en `sql/fixtures/dev`.

Consulta [la instalación limpia y la transición por BD sombra](docs/instalacion-flyway.md).
No ejecutes los scripts históricos como una cadena de instalación.
Configura las credenciales de MySQL en `.env` según `.env.example`.

## Lectura de facturas con IA

El microservicio [ms-inteligencia](ms-inteligencia/README.md) lee la foto o el PDF de una
factura con Gemini y SIGOC lo presenta como propuesta de compra en la vista **Compras**.
Es opcional: sin configuración, la compra se registra a mano como siempre.

## Avisos por Telegram

El microservicio [ms-notificaciones](ms-notificaciones/README.md) envía a Telegram el stock
mínimo (almacén y gerencia) y las obras con plazo vencido (gerencia). Cada persona vincula
su propia cuenta con el botón **Avisos Telegram**. Sin `MS_NOTIFICACIONES_URL` y
`NOTIFICACIONES_CLAVE_INTERNA` la función queda deshabilitada.

## Reportes inteligentes

En **Reportes**, gerencia y contabilidad tienen 5 análisis: riesgo de atraso, abastecimiento,
anomalías, flujo de caja y personal. Los modelos viven en
[ms-analitica](ms-analitica/README.md) y la lluvia pronosticada sale de la API pública
[Open-Meteo](https://open-meteo.com/) (CC BY 4.0, uso no comercial). Se ubica por el nombre de
la ciudad escrito al final de la ubicación de la obra. **El riesgo de atraso se entrena con
datos sintéticos y es solo orientativo.** Sin `MS_ANALITICA_URL` y `ANALITICA_CLAVE_INTERNA`
la función queda deshabilitada.

## Reconocimiento facial

| Variable | Valores | Notas |
|---|---|---|
| `SIGOC_BIOMETRIA_MOTOR` | `opencv` (por defecto) | Simulación permitida únicamente en pruebas aisladas con perfil `test`. |
| `SIGOC_BIOMETRIA_CLAVE` | 32 bytes en Base64 (AES-256) | Obligatoria en `prod`: sin ella la biometría responde 503. Si se cambia o pierde, hay que volver a enrolar. |
| `SIGOC_BIOMETRIA_MODELOS_DIR` | `models/face` (por defecto) | Solo para `opencv`. |

Los modelos YuNet y SFace no se versionan. Se descargan y verifican por SHA-256 con:

```powershell
.\scripts\descargar-modelos-faciales.ps1
```

En Linux: `sh scripts/descargar-modelos-faciales.sh models/face`. La cámara requiere HTTPS o `localhost`. Pruebas, permisos y rutas: `docs/fase4/reconocimiento-facial.md`.

## Ejecución y Pruebas

```powershell
# Ejecutar toda la suite de pruebas (unitarias + arranque completo contra MySQL)
.\mvnw.cmd clean verify

# Preparar TLS local (Java 21; no sobrescribe un almacén existente)
.\scripts\preparar-tls-local.ps1
# APP_BASE_URL en tu .env debe ser https://localhost:8080
.\mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=local
```

## Ejecución local con Docker Compose

Requiere Docker Desktop con Compose y una base MySQL 8 accesible. Este Compose
levanta sólo la aplicación; no crea ni elimina servidores o volúmenes de MySQL.

1. Si todavía no existe `.env`, copia `.env.example` y configura credenciales
   reales. Conserva tu `.env` actual si ya lo tienes.
2. Para MySQL instalado en Windows, usa `host.docker.internal` en `DB_URL`
   en lugar de `localhost`. Si MySQL está en otro contenedor, ambos deben
   compartir una red Docker y la URL debe usar el nombre del servicio MySQL.
3. Usa una BD vacía de ensayo o completa primero la
   [transición controlada](docs/instalacion-flyway.md) de una BD existente.
   Flyway migra al arrancar; no actives `baseline-on-migrate` ni Hibernate
   `update` para omitir los controles. El esquema requiere permisos DDL del
   migrador; la aplicación usa las credenciales DML configuradas por separado.

Desde PowerShell en la raíz del repositorio:

```powershell
# Sólo si aún no tienes .env:
if (-not (Test-Path .env)) { Copy-Item .env.example .env }
# Edita .env: APP_BASE_URL=https://localhost:8080
.\scripts\preparar-tls-local.ps1
docker compose config --quiet
docker compose up --build -d
docker compose logs -f web
```

Abre <https://localhost:8080>. `WEB_PORT` cambia el puerto publicado; el puerto
interno es 10000. Se publica únicamente en la interfaz local de la máquina.
Compose carga `.env` en ejecución y rechaza valores vacíos de `DB_URL`,
`DB_USERNAME` y `DB_PASSWORD` antes de crear el contenedor. Las credenciales
de migración pueden configurarse con `DB_MIGRATOR_USERNAME/PASSWORD`; si se
omiten, se usan las de conexión, que necesitarán permisos para migrar.

```powershell
# Detener y retirar los contenedores/red de este Compose:
docker compose down
```

`.env` y sus variantes privadas están excluidos del contexto de construcción
y de Git; no copies secretos al Dockerfile. Para inspeccionar la configuración
usa `config --quiet`: `config` sin esa opción puede mostrar credenciales.
El Dockerfile conserva compatibilidad con `PORT` de Render y ejecuta Java
con `exec` para que reciba la señal de parada del contenedor.

En IntelliJ puedes ejecutar `compose.yaml`; si ejecutas directamente el
Dockerfile, configura **Environment variables file** con la ruta de `.env`.

Todos los perfiles de ejecución mantienen HTTPS y cookies Secure. Compose usa
`seguro` y monta `.local/tls` sólo para lectura; el perfil `local` usa el mismo
almacén desde disco. El script genera un certificado autofirmado de desarrollo
de 30 días, para localhost/127.0.0.1, y una contraseña aleatoria en un archivo
privado; ninguno se incorpora a Git ni a la imagen. El navegador no confía por
defecto en ese certificado: importa únicamente su certificado público en tu
entorno de desarrollo o utiliza una CA local de confianza.

En producción usa un certificado de CA válido para el dominio, renovación,
un gestor de secretos y credenciales DDL/DML separadas; no uses el certificado
autofirmado ni el fallback de cuenta compartida como configuración productiva.
Consulta [seguridad y despliegue](docs/seguridad.md) para TLS, el proxy confiable
y el origen de callbacks. Sin certificado/configuración válida, el arranque
de Compose falla; no se degrada a HTTP.

## Capturas externas y recuperación

Hay un único flujo de captura, con tentativa persistida, reintentos idempotentes
y consolidación Pago–Ingreso 1:1. No se selecciona LEGACY/DURABLE. Eliminar del
entorno la propiedad retirada `sigoc.pago.modo-captura`; su presencia impide el
arranque. `PAGO_CAPTURAS_HABILITADAS=false` suspende operaciones nuevas.

CONTADOR puede consultar y resolver pendientes mediante API autenticada,
CSRF y evidencia trazable: [procedimiento y contrato](docs/fase-2/recuperacion-captura.md).

## Terminal de asistencia

La ruta `/marcar-asistencia` permite habilitar este navegador para una obra e identificar al trabajador por rostro.
Un RESIDENTE inicia sesión, selecciona la obra y habilita el terminal. Desde ese momento la sesión solo puede marcar
asistencia y cerrarse; no puede acceder a las demás APIs ni al panel. La autorización dura como máximo ocho horas,
sin extender el tiempo de inactividad de la sesión. Cambiar de obra exige cerrar el terminal y autenticar de nuevo.
Las coincidencias dudosas no se confirman desde el terminal: requieren revisión del residente fuera de él.

Flyway aplica V5 de biometría después de V1–V4. Se requiere clave privada AES-256 de 32 bytes en Base64,
modelos verificados y HTTPS. Sin clave no se cifran ni descifran plantillas y las operaciones dependientes responden 503.
No hay clave de desarrollo implícita. Ver `docs/fase4/terminal-asistencia.md`.
