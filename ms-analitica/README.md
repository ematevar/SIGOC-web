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
  `RiesgoAtraso`). Es experimental y orientativo: no demuestra precisión sobre obras reales
  ni ofrece una probabilidad calibrada. SIGOC muestra los IDs omitidos como `Sin resultado`,
  sin asignarles un cero ni clasificarlos como riesgo bajo. Rechaza respuestas de riesgo
  con valores ausentes, no finitos, fuera de [0,1], IDs duplicados o ajenos al pedido.
- Isolation Forest señala registros distintos de lo habitual, no errores ni fraude.
  Una persona debe revisarlos. Con menos de 8 registros no responde.
- La tendencia lineal no captura estacionalidad.

## Criterio del reporte de personal

SIGOC evalúa la asistencia y el número de registros separados de la producción. La lectura
de producción conserva una fila por trabajador y partida, con su unidad y sus días distintos
con producción. No suma cantidades de partidas diferentes, aunque compartan unidad.

Cada comparación de producción contiene al menos ocho trabajadores distintos con asistencia
y producción registrada, del mismo cargo, partida y unidad. Las partidas de obras diferentes
no se combinan. Un grupo menor se informa como insuficiente y no se envía al modelo; un
trabajador sin producción no se completa con cero. El modelo recibe solo IDs y la relación
logarítmica con la mediana de producción por día del grupo compatible, sin nombres ni cargos.

Las filas muestran partida y unidad para que la comparación pueda revisarse. “Por día” usa
los días con producción registrada, no horas trabajadas: no mide productividad por hora ni
ajusta complejidad, turnos o condiciones de trabajo. El resultado no justifica por sí solo
decisiones sobre una persona.

## Fallos y límites de espera de SIGOC

Las llamadas externas de cada reporte comparten un presupuesto monotónico de 30 segundos;
no se reinicia por obra ni por grupo de personal. El clima dispone de un máximo compartido
de 5 segundos dentro de ese presupuesto. La espera HTTP incluye conexión y lectura del
cuerpo, aunque el proveedor siga enviando fragmentos. No se agregan reintentos automáticos
a las llamadas al modelo. Estos límites acotan las esperas externas, no el tiempo de SQL,
la generación del archivo exportado ni el procesamiento local.

Una caída o respuesta meteorológica inválida abre una pausa de 30 segundos para todo el
proveedor, no solo para esa ciudad. Se conserva la caché válida durante una hora; si no hay
un dato vigente, se muestra `Sin datos`, sin reciclar pronósticos vencidos. Solo hay una
consulta meteorológica remota simultánea: otras solicitudes degradan sin esperar. Vencida
la pausa, la siguiente consulta prueba la recuperación. El estado de esta protección es
local a cada instancia de SIGOC.

Un pronóstico parcial o con valores nulos no se convierte en cero días de lluvia. Las
respuestas incompletas de tendencias o anomalías se rechazan con un error controlado de
servicio no disponible; no se generan proyecciones parciales ni falsos informes sin casos.
El caso de riesgo conserva los resultados válidos y marca los IDs omitidos `Sin resultado`.

## Ejecutar y probar

```
./mvnw spring-boot:run   # 127.0.0.1:8087; necesita .env (ver .env.example)
./mvnw verify
```
