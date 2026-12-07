# Control gerencial de obra

El inicio de GERENTE muestra el Tablero Gerencial. CONTADOR conserva el acceso a
reportes e imputa costos; RESIDENTE registra avance y consumo. La programación
vigente de las partidas es la fuente de PV. No se distribuyen egresos por peso ni
se interpreta el tiempo transcurrido como avance físico ejecutado.

## Valor ganado y fuente de costos

Para una partida, `BAC = presupuesto_total × peso_presupuestal / 100`.
Las fechas planificadas son inclusivas: al cierre del primer día se prevé
`1 / duración`, y al cierre del último día el 100 %. Se acota el progreso
planificado entre 0 y 100 %. Una partida sin fechas aporta cero PV y se identifica
como no programada; no hereda un calendario lineal de la obra.

| Indicador | Definición |
|---|---|
| PV | Suma de BAC de cada partida × fracción planificada al corte |
| EV | Suma de BAC de cada partida × último porcentaje físico registrado hasta el corte |
| AC | Egresos activos hasta el corte; sólo planilla se multiplica por el factor de carga social |
| SPI | EV / PV |
| CPI | EV / AC |
| EAC | BAC / CPI; usa BAC de obra o de partida según el nivel |
| Variación al término | BAC − EAC; negativa indica sobrecosto proyectado |
| Atraso por SPI | Máximo entre cero y `ceil(duración planificada × (1 / SPI − 1))` |

Los cocientes sin denominador positivo son `null`, nunca cero para aparentar una
medición. EAC no se estima si CPI no es positivo. Un SPI nulo o cero no permite
extrapolar días de atraso por ritmo. Los importes se presentan en soles y los
índices se calculan con mayor precisión antes de presentar dos decimales.

El índice global usa sumas de PV, EV y AC, no promedios de índices. Los días de
cartera muestran el máximo por obra, no una suma de obras paralelas.

`egreso` es la única fuente de AC: compras, consumos y cierres de planilla no se
vuelven a sumar. Es el costo gerencial sobre el egreso registrado, no una medida
adicional de devengo o de valorización de inventario consumido.

### Imputación explícita

La migración V7 añade `egreso.id_partida`, opcional y con identidad compuesta
partida/obra. Los registros anteriores permanecen sin imputar. CONTADOR puede
asignar o retirar una partida con `PUT /api/finanzas/egresos/{id}/partida` y cuerpo
`{"idPartida":200}` o `{"idPartida":null}`. La interfaz está en Finanzas y
Planillas → Egresos. Se imputa el egreso completo; no se fracciona ni se duplica.

El AC de la obra incluye todos sus egresos. Su desglose muestra **Sin imputar**;
si este monto es positivo, el CPI por partida se marca provisional. El comando
mantiene el importe, bloquea el egreso y registra `IMPUTAR_EGRESO` en la misma
transacción. No permite asignar una partida inactiva o de otra obra.

### Factor de carga social

`FACTOR_CARGA_SOCIAL=2.10` configura
`sigoc.reportes.factor-carga-social`; el mínimo admitido es 1.00. Se aplica sólo
al monto base de los egresos de planilla en EVM. No modifica egresos, jornales,
boletas ni cierres existentes. Se presupone que el egreso de planilla contiene
el jornal base; incluir allí cargas ya incorporadas y volver a aplicar el factor
duplicaría ese componente. 

Las consultas históricas aplican el plan y el factor vigentes: no son versiones
congeladas de una línea base contractual. Los cambios de programación permanecen
auditados. Una planificación incompleta o pesos distintos de 100 % se advierten
en el tablero y en sus indicadores. La analítica de riesgo usa el mismo plan
ponderado; no evalúa con el modelo una obra sin programación completa.

## Metrado y proyección de partidas críticas

`POST /api/avances` admite alternativamente `porcentajeAvance` o
`metradoEjecutado`. El segundo representa **metrado acumulado**, no un incremento
del día. Se calcula `metrado / metrado_planificado × 100`. No se admiten ambos a
la vez, valores fuera del plan, retrocesos ni fechas anteriores al último avance.
Se conserva el endpoint y la forma anterior por porcentaje. Las mediciones admiten cuatro decimales; una medición parcial no se redondea a 100 % hasta alcanzar el metrado planificado.

V8 guarda las mediciones directas; los avances anteriores conservan su porcentaje
y su metrado nulo. No se permite cambiar el denominador planificado de una
partida que ya registra movimientos.

La criticidad de las partidas se calcula automáticamente mediante CPM
(`holgura == 0`) a partir de sus fechas planificadas y dependencias (`FS`, `SS`,
`FF`, `SF` con desfase). Las partidas sin fechas quedan excluidas del grafo CPM.
Para una partida incompleta iniciada, se estima el tiempo restante
según su ritmo acumulado; sin avance se considera pendiente su duración completa.
Se compara la terminación estimada con su fin planificado. Si ya terminó, se
compara la fecha del último avance con dicho fin.

El atraso propio de cada partida programada se propaga a través del grafo de
dependencias para calcular el impacto real en la fecha fin proyectada de la
obra, incluso cuando una partida no crítica supera su holgura disponible. Ese
impacto desplaza la fecha fin proyectada sin sobrescribir las fechas
planificadas manualmente. `GET /api/avances/obra/{idObra}/cronograma` publica
dependencias, holgura, fechas tempranas/tardías, conflicto de precedencia y el
impacto por partida.

## Stock, compras y sobreconsumo

`GET /api/reportes/compras-requeridas` y el tablero publican:

- Promedio diario: consumo activo de los siete días calendario, incluido hoy,
  dividido por siete, también cuando hay días sin consumo.
- Cobertura: stock actual / promedio diario. Sin consumo reciente queda `null`,
  con la leyenda correspondiente; no significa cero días de cobertura.
- Demanda: presupuesto de material por partida menos consumo acumulado, acotado
  a cero. Incluye partidas incompletas de obras planificadas/en ejecución que
  comienzan hasta dentro de 14 días o ya tienen avance. Excluye finalizadas y
  obras suspendidas. Una partida sin fechas y sin avance no inventa demanda.
- Compra sugerida: máximo de demanda pendiente menos stock y cero. El stock
  global se descuenta una vez por material en la consulta consolidada.
- Inversión: cantidad sugerida × costo unitario de referencia. Un costo ausente
  con demanda pendiente deja la estimación consolidada sin determinar.

La cobertura siempre usa **stock actual**. El endpoint de compras acepta hoy,
no una fecha histórica; el tablero puede consultar EVM histórico y muestra por
separado la fecha actual de abastecimiento. No se reconstruye inventario pasado
con un saldo presente. La consulta no crea compras ni movimientos financieros.

RESIDENTE puede previsualizar el desvío mediante
`GET /api/consumos/desvio?idPartida=…&idMaterial=…&cantidad=…`.
Se calcula `% consumo acumulado proyectado − % avance físico`. Un valor positivo
alerta sobreconsumo temprano; no bloquea por sí solo una necesidad legítima.
Sí se bloquea una salida sin presupuesto, por encima del límite o sin stock.

GERENTE puede emitir `POST /api/consumos/autorizaciones` con `idPartida`,
`idMaterial`, `limite`, `validoHasta` y `motivo` (máximo 300 caracteres, conservado completo en auditoría). Es un límite **acumulado total**,
no una cantidad extra por cada petición. Debe superar un presupuesto existente.
La autorización vigente se verifica dentro de la transacción de cada salida.
Tiene identidad, actor, vencimiento y evidencia en auditoría; no entrega stock.
Dos salidas concurrentes se serializan por material y leen el consumo actual de
InnoDB para impedir que ambas gasten el mismo saldo presupuestal.

## Interfaz, CSP y recursos

ECharts 6.0.0 está versionado en `static/vendor/echarts.min.js`, con LICENSE,
NOTICE, origen e integridad del paquete. La tipografía se sirve desde
`static/fonts`, con licencias OFL. No hay CDN en tiempo de ejecución.
La CSP mantiene scripts, fuentes y conexiones del navegador en el propio origen;
no añade `unsafe-eval`.

Los tooltips se confinan al gráfico y usan texto de Canvas. `ResizeObserver`
redimensiona cada instancia. Al refrescar, salir de una vista o fallar la
configuración del gráfico, se liberan instancias y observadores. Las tablas
mantienen desplazamiento interno y la página se comprueba a 360 y 390 píxeles.
Las alertas de ms-analitica se consultan desde el tablero y degradan a un mensaje
de reintento sin borrar los indicadores EVM si el servicio no está disponible.

## Verificación

```powershell
./mvnw.cmd test
./mvnw.cmd "-Dtest=ArquitecturaHexagonalFitnessTest,*Modular*Test,InventarioSqlTest" test
node --experimental-vm-modules --test scripts/fase*-*.test.cjs
./mvnw.cmd verify
```

Las integraciones requieren Docker para MySQL efímero. En el entorno local que
expone Docker por TCP se puede definir `DOCKER_HOST=tcp://127.0.0.1:2375`.
`ControlGerencialMySqlIT` comprueba EVM, no duplicación, imputación, stock,
autorizaciones, concurrencia, metrados, restricciones SQL y navegación móvil.
Las evidencias generadas quedan en `target/`, fuera del versionado.

Referencias de implementación de ECharts:
[contenedor y resize](https://echarts.apache.org/handbook/en/concepts/chart-size/),
[tooltip confinado](https://apache.googlesource.com/echarts-doc/+/refs/heads/master/en/option/component/tooltip.md).

### Resultado local del 7 de diciembre de 2026

- `./mvnw.cmd -o verify`: BUILD SUCCESS; 301 pruebas unitarias y 146 de
  integración, sin fallos, errores ni omisiones.
- Gates acumulados G0–G7: aprobados; incluyen 25 pruebas de arquitectura y
  53 pruebas JavaScript aprobadas.
- Navegador general: 34 escenarios aprobados. Control gerencial: seis
  escenarios adicionales, con CSP sin solicitudes externas y sin desborde
  horizontal a 360 y 390 px.
- Caída y recuperación: nueve procesos verificados; el manifiesto se inicia
  en cada ejecución para evitar mezclar evidencias de corridas anteriores.
- Cierre: 24 pools Hikari cerrados y ningún timeout de salida de JVM;
  sin procesos de aplicación ni contenedores de prueba activos al finalizar.

La evidencia reproducible de esta ejecución está en
`target/control-verify-cierre.log`, `target/control-gates.json` y
`target/control-gerencial-browser.json`; no se versionan estos artefactos.
