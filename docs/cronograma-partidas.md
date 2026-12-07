# Cronograma de partidas

El visor Gantt está en **Avances Físicos → Cronograma de partidas**. Selecciona la obra, elige escala de
meses o semanas y filtra las partidas por estado. «Ver hoy» centra la fecha
actual cuando pertenece al período de la obra. La tabla permite desplazamiento
horizontal, conserva el nombre de cada partida a la vista y presenta los datos
también en texto para lectores de pantalla.

GERENTE y RESIDENTE pueden programar y reprogramar partidas de obras operables.
CONTADOR tiene consulta por sus permisos actuales de avances. ADMIN no recibe
permisos de negocio adicionales.

## Reglas

- Cada partida puede tener un inicio y un fin planificados, ambos inclusive.
- Las partidas existentes quedan sin programar: la migración V6 no inventa fechas.
- Ambas fechas son obligatorias al programar; el API admite ambas nulas para
  retirar la programación, dejando evidencia en auditoría.
- El rango debe pertenecer al período de la obra. No se permite acortar una obra
  si eso deja partidas activas fuera de ella, ni trasladar una partida programada
  a una obra cuyo período no la contenga.
- Se bloquea la obra antes de leer y guardar la programación. La programación y
  la auditoría se confirman en la misma transacción.
- Cada programación registra actor, partida, obra, fechas anteriores y nuevas
  mediante el evento `PROGRAMAR_PARTIDA`; no modifica avances ni valorizaciones.
- «Vencida» significa fin anterior a hoy y avance físico inferior al 100 %.
  «Por vencer» identifica partidas iniciadas que terminan entre hoy y siete días.
- El porcentaje es el último avance físico registrado hasta hoy. No se supone
  una distribución lineal del trabajo ni se deduce avance esperado por tiempo.
- Las dependencias entre partidas admiten tipos `FS`, `SS`, `FF` y `SF` con
  desfase en días calendario (positivo, cero o negativo). Ambas partidas deben
  pertenecer a la misma obra, estar activas y contar con fechas planificadas.
- No se permiten autodependencias ni ciclos en el grafo. Tampoco se permite
  retirar las fechas de una partida mientras mantenga dependencias activas.
- La criticidad (`holguraDias == 0`) se calcula automáticamente mediante CPM
  sobre días calendario inclusivos. Si las fechas planificadas manualmente
  violan una precedencia, el visor muestra una alerta de conflicto sin
  sobrescribir las fechas registradas.

La referencia de fecha de la interfaz usa America/Lima, igual que el resto del
sistema. Los cálculos de días no dependen de cambios de hora del navegador.

## Contrato y verificación

`GET /api/partidas?idObra=…` incluye `fechaInicioPlan`, `fechaFinPlan` y `critica`.
`PUT /api/partidas/{id}/programacion` recibe `idObra`, `fechaInicioPlan` y
`fechaFinPlan`. Exige sesión, CSRF y `GESTIONAR_PARTIDAS`; valida la pertenencia
de la partida a la obra indicada y recalcula la criticidad CPM.
`GET /api/obras/{idObra}/dependencias`, `GET /api/partidas/{id}/dependencias`,
`POST /api/obras/{idObra}/dependencias` y
`DELETE /api/partidas/dependencias/{idDependencia}` gestionan dependencias con
auditoría (`CREAR_DEPENDENCIA_PARTIDA`, `ELIMINAR_DEPENDENCIA_PARTIDA`).
`GET /api/avances/obra/{idObra}/cronograma` expone dependencias, holgura en
días, fechas tempranas/tardías, criticidad CPM, conflicto de precedencia y la
proyección de fin de obra por propagación de atrasos.

```powershell
./mvnw.cmd test
node --test scripts/fase3-cronograma.test.cjs
./mvnw.cmd "-Dit.test=CronogramaPartidasMySqlIT,MigracionBiometriaMySqlIT,NavegadorFase3MySqlIT" verify
```

Las pruebas de integración usan MySQL efímero de Testcontainers. Las pruebas de
navegador comprueban guardado, escalas, filtros, permisos y ausencia de desborde
de la página a 390 y 360 píxeles. Las capturas de prueba quedan en `target/`.

Esta ampliación incorpora planificación visual por partida, dependencias con
cálculo automático de ruta crítica (CPM) y propagación de atrasos. No incluye
recursos ni edición por arrastre.
