# ADR-002: stack uniforme Java 21 + Spring Boot, sin Python

Estado: aceptado. Fecha: 2026-12-09.

## Contexto

La analítica predictiva suele hacerse en Python (scikit-learn). Incorporarlo habría
añadido un segundo lenguaje, otro gestor de dependencias, otra imagen base, otras
herramientas de prueba y otro análisis de calidad, para un equipo universitario pequeño y
con un único pipeline de CI.

## Decisión

Todo el código ejecutable de producción usa **Java 21 y Spring Boot 4.1** con el mismo
BOM de Spring (`spring-framework.version` fijado por la misma CVE en los cuatro `pom.xml`):
el monolito y los tres microservicios. Los modelos de `ms-analitica` se implementan en Java
puro (ver ADR-005), sin librerías de aprendizaje automático. Cada proyecto trae su
`mvnw` y se construye con `maven:3.9-eclipse-temurin-21` y corre sobre
`eclipse-temurin:21-jre` con usuario sin privilegios (UID 10001).

Los únicos scripts fuera de Java son utilidades de desarrollo y CI (Node para las pruebas
del frontend y Playwright; Python solo en los *gates* de CI y el ensayo Docker). No se
despliegan ni atienden solicitudes.

## Consecuencias

- Un solo conjunto de herramientas: `./mvnw verify`, JUnit 5, ArchUnit, JaCoCo,
  SonarCloud y Dependabot cubren los cuatro servicios.
- Los modelos son pequeños, deterministas (semilla fija) y explicables en la sustentación.
- Costo: no se aprovecha el ecosistema de Python; modelos más complejos exigirían
  revisar esta decisión con otro ADR.

## Evidencia

- `pom.xml`, `ms-*/pom.xml`: `<java.version>21</java.version>`, padre
  `spring-boot-starter-parent` 4.1.2.
- `.github/workflows/ci.yml`: un job por servicio con `setup-java` 21 (Temurin).
- `Dockerfile` y `ms-*/Dockerfile`: imágenes Temurin 21 multietapa.
