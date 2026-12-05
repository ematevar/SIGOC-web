# ms-analitica

Microservicio de SIGOC con los modelos de los reportes inteligentes. Java 21 y Spring Boot,
sin base de datos. Recibe identificadores opacos y números: ningún nombre ni DNI.

## Contrato v1

Todas las rutas exigen la cabecera `X-Api-Key`; solo `/actuator/health` es libre.

| Ruta (`POST`) | Modelo | Uso |
|---|---|---|
| `/api/v1/riesgo-atraso` | Random Forest | Riesgo de atraso por obra |
| `/api/v1/anomalias` | Isolation Forest | Compras, consumos y personal atípicos |
| `/api/v1/tendencias` | Regresión lineal | Demanda de materiales y flujo de caja |

Los tres modelos están implementados en `modelos/`, sin librerías de aprendizaje automático.

## Limitaciones que deben decirse

- **El riesgo de atraso se entrena con datos sintéticos** (semilla fija, regla en
  `RiesgoAtraso`). Es orientativo: no demuestra precisión sobre obras reales.
- Isolation Forest señala registros distintos de lo habitual, no errores ni fraude.
  Una persona debe revisarlos. Con menos de 8 registros no responde.
- La tendencia lineal no captura estacionalidad.

## Ejecutar y probar

```
./mvnw spring-boot:run   # 127.0.0.1:8087; necesita .env (ver .env.example)
./mvnw verify
```
