# ADR-004: seguridad interna con `X-Api-Key`, límite por origen y gitleaks

Estado: aceptado. Fecha: 2026-12-09.

## Contexto

Los microservicios consumen cuotas pagadas o limitadas (Gemini, Telegram) y aceptan
datos que luego se muestran en SIGOC. Una llamada no autorizada, un abuso desde el
navegador o una llave subida por error a GitHub tendrían costo económico y de seguridad.

## Decisión

1. **Clave interna por servicio** en la cabecera `X-Api-Key`:
   `SERVICIO_CLAVE_INTERNA` (IA), `NOTIFICACIONES_CLAVE_INTERNA` y
   `ANALITICA_CLAVE_INTERNA`. Cada `ClaveInternaFilter` compara con
   `MessageDigest.isEqual` (tiempo constante), deja libre solo `/actuator/health` y
   **falla cerrado**: sin clave configurada responde 503, con clave errónea 401.
2. **Las llaves de proveedores no llegan al monolito.** `GEMINI_API_KEY` vive solo en
   `ms-inteligencia/.env` y `TELEGRAM_BOT_TOKEN` solo en `ms-notificaciones/.env`.
3. **Transporte interno controlado.** `OrigenInterno.validar` exige HTTPS salvo en
   `localhost` o en la red interna de contenedores; Compose no publica los puertos de los
   servicios.
4. **Límite de solicitudes por origen** (`LimiteSolicitudesPublicasFilter`, ventana de
   60 s): login y CAPTCHA 120/min, lectura con IA y acciones de Telegram 10/min, reportes
   inteligentes 30/min y portal público de pago 60/min. Responde 429 con `Retry-After`.
5. **Secretos solo en `.env`** (excluidos de Git y del contexto Docker) y **gitleaks**
   en dos capas: el hook `.githooks/pre-commit` bloquea el commit y el workflow
   `seguridad.yml` escanea todo el historial con una versión fija verificada por checksum
   y salida `--redact`. Los falsos positivos se documentan en `.gitleaksignore`.

## Consecuencias

- Un atacante en la red no puede gastar la cuota de IA ni enviar mensajes por el bot.
- Un error de configuración se nota de inmediato (503 explícito) en vez de quedar abierto.
- Costo: hay que rotar tres claves internas y mantenerlas iguales en los dos `.env` de
  cada par. El límite es por instancia (memoria local), suficiente para un despliegue único.

## Evidencia

- `ms-*/src/main/java/**/ClaveInternaFilter.java` y sus pruebas de API.
- `modules/identidad/infrastructure/security/LimiteSolicitudesPublicasFilter.java`.
- `shared/kernel/OrigenInterno.java`, `.gitignore`, `.dockerignore`, `.env.example`.
- `.githooks/pre-commit`, `.github/workflows/seguridad.yml`.
