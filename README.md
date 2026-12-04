# SIGOC Web — Sistema de Gestión y Control de Obras Civiles

Aplicación web en **Spring Boot 4.1.2 (Java 21)** implementada bajo **Arquitectura Hexagonal** (Puertos y Adaptadores) para gestión integral de obras civiles, recursos, planillas, valorizaciones, comprobantes internos y cobranza en línea.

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
estan documentadas en [ADR-001](docs/adr/ADR-001-fronteras-datos-y-extraccion.md).
Las decisiones de snapshots y normalizacion estan en
[arquitectura de datos](docs/arquitectura-datos-normalizacion.md).


## Módulos y Requisitos (SRS / SAD)

| Módulo | Requisitos | Casos de Uso / Endpoints |
|---|---|---|
| Seguridad y Usuarios | RF-01, RF-02, RNF-06, RNF-07 | Login con CAPTCHA de un solo uso, PBKDF2-SHA256 (`PBKDF2$120000$...`), bloqueo tras 5 intentos fallidos, cambio obligatorio de clave inicial, revalidación de sesión contra BD + CSRF y CRUD de usuarios con roles `ADMIN`, `RESIDENTE`, `ALMACENERO`, `CONTADOR` (`/api/auth`, `/api/usuarios`, `/api/roles`) |
| Obras, Partidas y Clientes | RF-03, RF-04 | CRUD Obras con FK `id_cliente`, inmutabilidad de obras finalizadas, Partidas por obra con validación de suma de pesos ≤ 100%, bloqueo de edición de obra/unidad con movimientos y asignación de materiales presupuestados (`/api/obras`, `/api/partidas`, `/api/clientes`) |
| Avances Físicos | RF-05 | Registro de avances por partida y cálculo ponderado acumulado sobre peso presupuestal (`/api/avances`) |
| Materiales, Proveedores, Compras y Consumos | RF-06, RF-07, RF-08, RF-09 | Catálogo con alertas de stock mínimo, compras multi-ítem por comprobante con egreso automático `Material`, consumos con bloqueo pesimista de stock (`/api/materiales`, `/api/proveedores`, `/api/compras`, `/api/consumos`) |
| Personal, Asistencia y Producción | RF-10, RF-11, RF-12 | Empleados, asistencia individual y matriz en lote por obra/fecha (`/api/asistencias/lote`), producción (`/api/empleados`, `/api/asistencias`, `/api/produccion`) |
| Finanzas y Planillas | RF-13, RF-14, RF-15 | Ingresos en rango planificado, previsualización y cierre inmutable de planilla sin solapamientos ni exclusión indebida de retirados (`/api/finanzas/**`) |
| Valorizaciones, CV01 PDF, Enlace 72h y Pasarelas | RF-18..RF-21 | Valorización automática por rango de fechas y avance físico acumulado, comprobante interno `CV01-XXXXXX` PDF (`Sin valor tributario SUNAT`), enlace público 72h (`/pago/{codigoPago}`), tarjeta simulada Visa/Mastercard (Luhn + rechazo prueba `0002`), PayPal REST v2 Sandbox (`USD`) con tipo de cambio (`/api/tipo-cambio`) e ingreso automático 1:1 (`/api/valorizaciones`, `/api/pagos`, `/api/public/pagos`) |
| Reportes Gerenciales | RF-16, RF-22 | Curva S, Consumo real vs. presupuestado, Productividad personal, Financiero y Valorizaciones/Cobranzas con gráficos SVG en los 5 reportes y exportación completa **PDF 1.4 (OpenPDF)**, **Excel (.xlsx)** y **CSV UTF-8** (`/api/reportes`, `/api/reportes/exportar`) |

## Base de Datos y Variables de Entorno (MySQL 8)

El esquema vigente se instala exclusivamente con Flyway desde `src/main/resources/db/migration`.
Hibernate usa `ddl-auto=validate`. Los SQL anteriores se conservan como historia y los
fixtures destructivos están separados en `sql/fixtures/dev`.

Consulta [la instalación limpia y la transición por BD sombra](docs/instalacion-flyway.md).
No ejecutes los scripts históricos como una cadena de instalación.
Configura las credenciales de MySQL en `.env` según `.env.example`.

## Ejecución y Pruebas

```powershell
# Ejecutar toda la suite de pruebas (unitarias + arranque completo contra MySQL)
.\mvnw.cmd clean verify

# Levantar el servidor web en http://localhost:8080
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
# Edita .env antes de continuar.
docker compose config --quiet
docker compose up --build -d
docker compose logs -f web
```

Abre <http://localhost:8080>. `WEB_PORT` cambia el puerto publicado; el puerto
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

El perfil `local` permite HTTP para la demostración en localhost y Compose lo
selecciona por defecto. La configuración general y el perfil `seguro` exigen
HTTPS. Consulta [seguridad y despliegue](docs/seguridad.md) para configurar TLS,
el proxy confiable y el origen de callbacks.
