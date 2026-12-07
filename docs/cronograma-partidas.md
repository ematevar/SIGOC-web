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
  una distribución lineal del trabajo ni se calcula avance esperado o ruta crítica.

La referencia de fecha de la interfaz usa America/Lima, igual que el resto del
sistema. Los cálculos de días no dependen de cambios de hora del navegador.

## Contrato y verificación

`GET /api/partidas?idObra=…` incluye `fechaInicioPlan` y `fechaFinPlan`.
`PUT /api/partidas/{id}/programacion` recibe `idObra`, `fechaInicioPlan` y
`fechaFinPlan`. Exige sesión, CSRF y `GESTIONAR_PARTIDAS`; valida la pertenencia
de la partida a la obra indicada.

```powershell
./mvnw.cmd test
node --test scripts/fase3-cronograma.test.cjs
./mvnw.cmd "-Dit.test=CronogramaPartidasMySqlIT,MigracionBiometriaMySqlIT,NavegadorFase3MySqlIT" verify
```

Las pruebas de integración usan MySQL efímero de Testcontainers. Las pruebas de
navegador comprueban guardado, escalas, filtros, permisos y ausencia de desborde
de la página a 390 y 360 píxeles. Las capturas de prueba quedan en `target/`.

Esta ampliación incorpora planificación visual por partida. No incluye
dependencias entre partidas, ruta crítica, recursos ni edición por arrastre.
