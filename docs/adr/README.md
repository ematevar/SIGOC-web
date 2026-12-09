# Registro de decisiones de arquitectura (ADR)

Cada ADR explica una decisión tomada en SIGOC Web, el contexto que la motivó y sus
consecuencias. Todos describen el código actual de `main`, no planes futuros, salvo
cuando se indica expresamente.

| ADR | Decisión | Estado |
| --- | --- | --- |
| [ADR-001](ADR-001-arquitectura-hexagonal-y-microservicios.md) | Monolito modular hexagonal y tres microservicios de apoyo | Aceptado |
| [ADR-002](ADR-002-stack-uniforme-java-21.md) | Stack uniforme Java 21 + Spring Boot, sin Python | Aceptado |
| [ADR-003](ADR-003-aislamiento-datos-e-identidad.md) | Aislamiento de bases de datos y protección de la identidad | Aceptado |
| [ADR-004](ADR-004-seguridad-interna-api-key-limites-gitleaks.md) | `X-Api-Key`, límite por origen y gitleaks | Aceptado |
| [ADR-005](ADR-005-analitica-predictiva-y-clima.md) | Analítica predictiva en Java y clima de Open-Meteo | Aceptado (riesgo de atraso: experimental) |
| [ADR-006](ADR-006-pasarela-de-pago-y-flujo-publico.md) | Pasarela de pago y portal público desacoplado | Aceptado |
| [ADR-007](ADR-007-fronteras-datos-y-extraccion.md) | Fronteras de datos y extracción gradual (antes ADR-001) | Aceptado |

## Guía rápida para la sustentación

1. **Qué es:** un monolito modular hexagonal (seis módulos de negocio con
   `api / domain / application / infrastructure`) y tres microservicios Java que hacen
   lo que no debe vivir en el núcleo: leer facturas con IA, enviar avisos por Telegram y
   ejecutar modelos analíticos. → ADR-001.
2. **Por qué un solo stack:** el equipo mantiene, prueba y despliega todo con las mismas
   herramientas (Maven, JUnit, Docker, SonarCloud). → ADR-002.
3. **Cómo se protegen los datos:** cada servicio tiene su propio almacenamiento o ninguno;
   la identidad (`usuario`, `rol`, PBKDF2-SHA256) solo la toca el módulo Identidad. → ADR-003, ADR-007.
4. **Cómo se protegen las integraciones:** clave interna por servicio, comparación en tiempo
   constante, límites por origen y escaneo de secretos en cada commit y en CI. → ADR-004.
5. **IA y analítica honestas:** Gemini propone y la persona decide; los modelos son Java
   puro, explicables y con límites declarados en pantalla. → ADR-005.
6. **Cobro sin riesgo de doble captura:** enlace público de 72 h, tentativa persistida y
   consolidación Pago–Ingreso 1:1. → ADR-006.

## Formato

Contexto → Decisión → Consecuencias (positivas y costos) → Evidencia en el código.
Un ADR nuevo no edita el anterior: lo reemplaza con otro número y lo cita.
