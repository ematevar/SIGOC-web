# ADR-005: analítica predictiva en Java puro y pronóstico de Open-Meteo

Estado: aceptado; el modelo de riesgo de atraso es **experimental**. Fecha: 2026-12-09.

## Contexto

Gerencia y contabilidad necesitan anticipar problemas: obras que se atrasarán, materiales
que se agotarán, compras o consumos inusuales, déficit de caja y casos de personal que
conviene revisar. No hay suficiente historial real etiquetado para entrenar y validar un
modelo con rigor estadístico.

## Decisión

1. **Cinco reportes inteligentes** en *Reportes*, generados por
   `GestionarReporteInteligente` (solo lectura) y exportables a PDF, Excel y CSV:

   | Reporte | Modelo en `ms-analitica` | Datos |
   | --- | --- | --- |
   | Riesgo de atraso | Random Forest (`BosqueAleatorio`) | Avance planificado vs. ejecutado, asistencia 30 días, días de lluvia |
   | Abastecimiento | Regresión lineal | Consumo semanal de 8 semanas → demanda a 4 semanas |
   | Anomalías | Isolation Forest (`BosqueAislamiento`) | Compras y consumos de 180 días vs. mediana del material |
   | Flujo de caja | Regresión lineal | Ingresos y egresos de meses completos → 3 meses |
   | Personal | Isolation Forest | Asistencia, registros y producción por día dentro del mismo cargo, partida y unidad |

2. **Modelos implementados en Java puro** (ADR-002), con semilla fija y sin
   dependencias de ML.
3. **El riesgo de atraso se entrena con datos sintéticos** generados por una regla
   (`RiesgoAtraso`). La pantalla y el PDF lo declaran: no es una probabilidad calibrada.
4. **Clima por ciudad de obra con Open-Meteo** (sin llave): de la ubicación se toma solo
   el nombre de la ciudad (`OpenMeteoAdapter.ciudades`), se geocodifica en Perú y se
   cuentan los días con lluvia ≥ 1 mm en 7 días. Caché de 1 h, una consulta remota a la
   vez, pausa de 30 s tras un fallo y presupuesto de 5 s dentro de los 30 s del reporte.
5. **Honestidad ante datos insuficientes:** mínimos explícitos (20 registros, 8 personas
   por grupo, 3 meses de caja). Si no se cumplen, el reporte lo dice en sus notas en vez de
   inventar resultados; una obra sin respuesta válida se muestra como `Sin resultado`, no
   como riesgo bajo.

## Consecuencias

- Los resultados orientan una revisión humana; Isolation Forest señala casos distintos,
  no fraude ni errores.
- Si `ms-analitica` o Open-Meteo no responden, el reporte muestra un error controlado
  (503) o `Sin datos` de clima, y el resto del sistema sigue operando.
- Costo: sin datos reales etiquetados no se puede afirmar precisión; reemplazar el
  entrenamiento sintético exige un nuevo ADR con métricas de validación.

## Evidencia

- `ms-analitica/src/main/java/com/sigoc/analitica/modelos/*`, `ms-analitica/README.md`.
- `read/reportes/application/usecases/GestionarReporteInteligente.java`.
- `read/reportes/infrastructure/adapters/OpenMeteoAdapter.java`, `ModelosHttpAdapter.java`.
- Pruebas: `GestionarReporteInteligenteTest`, `ResilienciaReportesHttpTest`,
  `scripts/fase5-reportes-inteligentes.test.cjs`.
