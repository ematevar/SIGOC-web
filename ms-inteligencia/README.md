# ms-inteligencia

Microservicio de IA de SIGOC. Lee la foto o el PDF de una factura con Gemini y devuelve
los datos como **propuesta** para que una persona los revise. Si la foto trae el QR de SUNAT,
lo usa para comprobar los datos clave que leyó la IA. No tiene base de datos y
no guarda nada: SIGOC sigue siendo el único que registra compras, con sus propias reglas.

- Java 21 · Spring Boot 4.1.2 (las mismas versiones que SIGOC)
- Puerto: **8085**
- Arquitectura hexagonal, vigilada con pruebas ArchUnit

## Cómo está organizado

```
domain/          Reglas puras, sin Spring: Documento, FacturaLeida, VerificadorFactura
application/     Caso de uso LeerFactura y sus puertos (entrada y salida)
infrastructure/
  gemini/        Único lugar que conoce a Google (adaptador del puerto de salida)
  qr/            Lee el QR de la foto con ZXing, sin internet ni IA
  web/           API HTTP, clave interna y errores
  config/        Conecta las piezas
```

Si mañana se cambia Gemini por otra IA, solo se reemplaza `infrastructure/gemini`.

## Configurar

1. Saca tu llave gratis en Google AI Studio: https://aistudio.google.com/apikey
2. Abre el archivo `.env` (en esta carpeta) y pégala después de `GEMINI_API_KEY=`.
3. `SERVICIO_CLAVE_INTERNA` ya viene generada. Es la clave que SIGOC usará para llamar al servicio.

El `.env` está en `.gitignore`: **nunca se sube a GitHub**. Para el equipo existe `.env.example`.

## Ejecutar

```powershell
$env:MAVEN_OPTS="-Djavax.net.ssl.trustStoreType=Windows-ROOT"
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.jvmArguments=-Djavax.net.ssl.trustStoreType=Windows-ROOT"
```

En Windows, `-Djavax.net.ssl.trustStoreType=Windows-ROOT` hace que Java use los certificados
de Windows; sin eso la conexión segura con Google falla. En el VPS con Linux no hace falta.

Modelo por defecto: `gemini-3.5-flash-lite` (lee una factura en unos 3 segundos).
Se cambia con `GEMINI_MODELO` en el `.env`. Google retira modelos con el tiempo: si el
servicio responde "El modelo de IA configurado ya no existe", basta con poner uno vigente.

## Probar

Estado (debe decir `DISPONIBLE` cuando la llave está puesta):

```powershell
$k = (Get-Content .env | Select-String '^SERVICIO_CLAVE_INTERNA=').ToString().Split('=',2)[1]
curl.exe -H "X-Api-Key: $k" http://localhost:8085/api/v1/estado
```

Leer una factura (cambia la ruta por la de tu foto):

```powershell
curl.exe -H "X-Api-Key: $k" -F "archivo=@C:\ruta\factura.jpg" http://localhost:8085/api/v1/facturas/lecturas
```

## Contrato v1 (lo que usará SIGOC)

`POST /api/v1/facturas/lecturas` · multipart, campo `archivo` (JPG, PNG, WEBP o PDF, máx. 8 MB) · cabecera `X-Api-Key`

Respuesta 200:

```json
{
  "rucEmisor": "20131312955",
  "razonSocialEmisor": "Ferretería Los Andes SAC",
  "tipoComprobante": "FACTURA",
  "serieNumero": "F001-000245",
  "fechaEmision": "2026-11-28",
  "moneda": "PEN",
  "items": [
    { "descripcion": "Cemento Portland", "unidad": "bls", "cantidad": 100, "precioUnitario": 26.50, "importe": 2650.00 }
  ],
  "subtotal": 2650.00,
  "igv": 477.00,
  "total": 3127.00,
  "advertencias": [],
  "verificacionQr": "COINCIDE",
  "requiereRevision": true
}
```

Cualquier campo puede venir `null` si no se leyó. `advertencias` dice qué revisar
(RUC que no pasa el dígito verificador de SUNAT, montos que no cuadran, fecha futura…).

`verificacionQr`:

| Valor | Significado |
|---|---|
| `COINCIDE` | La foto trae el QR de SUNAT y RUC, serie, número, fecha, IGV y total coinciden con lo que leyó la IA |
| `NO_COINCIDE` | Algo no coincide; `advertencias` dice qué (por ejemplo: "El QR dice total 4820.60, pero la IA leyó 4802.60. Revisa la foto.") |
| `SIN_QR` | No se encontró un QR de SUNAT (comprobante de papel, PDF, WEBP o QR ilegible). La lectura con IA vale igual |

El QR **no reemplaza a la IA**: solo trae los datos generales, no los materiales ni los precios.
Tampoco corrige nada: avisa y la persona decide.

Errores (siempre `{codigo, mensaje}`):

| HTTP | codigo | Qué debe hacer SIGOC |
|---|---|---|
| 400 | `DOCUMENTO_INVALIDO` | Pedir otro archivo |
| 401 | `NO_AUTORIZADO` | Revisar la clave interna |
| 413 | `DOCUMENTO_MUY_GRANDE` | Pedir una foto más liviana |
| 422 | `LECTURA_FALLIDA` | Ofrecer llenado manual |
| 503 | `LECTOR_NO_DISPONIBLE` | Ofrecer llenado manual |

## Pruebas

```powershell
.\mvnw.cmd test
```

50 pruebas: reglas del dominio (incluida la comparación con el QR), caso de uso, adaptador de
Gemini simulado (no gasta cuota), lector de QR con imágenes generadas, API completa por HTTP
y reglas de arquitectura.

## Privacidad

La imagen de la factura se envía a Google (Gemini) para leerla. Debe mencionarse en la
documentación del sistema. La llave de Gemini solo vive en este servicio, nunca en SIGOC.

## Integración con SIGOC

SIGOC llama al servicio desde `POST /api/ia/facturas/lecturas` (rol ALMACENERO, máximo
2 MB y 10 solicitudes por minuto y origen) y muestra la propuesta en **Compras**. No
registra nada: la persona revisa y usa el registro de compras normal.

Variables:

| Dónde | Variable |
|---|---|
| `.env` de SIGOC | `MS_INTELIGENCIA_URL=http://localhost:8085` y `SERVICIO_CLAVE_INTERNA` |
| `ms-inteligencia/.env` | `GEMINI_API_KEY` y la misma `SERVICIO_CLAVE_INTERNA` |

Con Docker Compose la URL la fija `compose.yaml`, el puerto no se publica y la clave
interna se toma del `.env` de la raíz. La llave de Gemini no se entrega a SIGOC.
Por defecto el servicio solo escucha en `127.0.0.1`.

## Esperas y recuperación del proveedor

`GEMINI_TIMEOUT_SEGUNDOS` es un presupuesto total por lectura (40 segundos por defecto,
limitado a 5–60 segundos). Incluye el primer intento, la pausa y el único reintento permitido
ante HTTP 500/503. Una pérdida de conexión o un timeout no disparan reenvíos automáticos.
La espera de lectura se cancela incluso si el cuerpo llega por fragmentos; la interrupción
impide iniciar el segundo intento. El cliente HTTP se cancela al cerrar el servicio.

SIGOC espera como máximo 90 segundos al servicio de lectura (la configuración no puede
ampliar ese límite); el servicio de avisos tiene un límite de 15 segundos por solicitud.
Estos límites HTTP incluyen conexión y cuerpo, no el procesamiento local del documento.
Ante una caída se devuelve un error controlado y se conserva la alternativa de registrar
la compra manualmente. Ninguna lectura ni reintento registra una compra por sí mismo.
