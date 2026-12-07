const {test} = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const fuente = fs.readFileSync(path.join(__dirname, '../src/main/resources/static/js/capabilities/obras/cronograma.js'), 'utf8')
    .replace(/^import .*;\r?\n/, '');
const modulo = import('data:text/javascript;base64,' + Buffer.from(fuente).toString('base64'));
const obra = {fechaInicioPlan: '2026-12-01', fechaFinPlan: '2026-12-31'};
const partida = {idPartida: 1, fechaInicioPlan: '2026-12-01', fechaFinPlan: '2026-12-06'};
test('calendario estricto: rechaza fechas inexistentes y respeta año bisiesto', async () => {
    const {diaCalendario} = await modulo;
    assert.equal(diaCalendario('2026-02-29'), null);
    assert.notEqual(diaCalendario('2028-02-29'), null);
    assert.equal(diaCalendario(null), null);
    assert.equal(diaCalendario('2026-12-07T00:00:00Z'), null);
});
test('partidas antiguas quedan sin programar, sin heredar fechas de obra', async () => {
    const {construirCronograma} = await modulo;
    const modelo = construirCronograma(obra, [{idPartida: 1}], [], '2026-12-07');
    assert.equal(modelo.filas[0].estado, 'Sin programar');
    assert.equal(modelo.filas[0].inicio, null);
});
test('vencimiento depende de fecha y avance registrado, nunca de avance esperado lineal', async () => {
    const {construirCronograma} = await modulo;
    const fila = construirCronograma(obra, [partida], [{idPartida: 1, fechaReporte: '2026-12-05', porcentajeAvance: 50}], '2026-12-07').filas[0];
    assert.equal(fila.estado, 'Vencida'); assert.equal(fila.avance, 50);
    assert.equal(construirCronograma(obra, [partida], [{idPartida: 1, fechaReporte: '2026-12-05', porcentajeAvance: 100}], '2026-12-07').filas[0].estado, 'Completada');
});
test('la fecha de fin es inclusiva; filtra reportes futuros', async () => {
    const {construirCronograma} = await modulo;
    const fila = construirCronograma(obra, [partida], [{idPartida: 1, fechaReporte: '2026-12-08', porcentajeAvance: 100}], '2026-12-06').filas[0];
    assert.equal(fila.estado, 'Por vencer'); assert.equal(fila.avance, 0);
});
test('una partida de un solo día es válida y un rango invertido queda sin programar', async () => {
    const {construirCronograma} = await modulo;
    const filas = construirCronograma(obra, [{...partida, fechaInicioPlan: '2026-12-06'}, {...partida, idPartida: 2, fechaInicioPlan: '2026-12-10'}], [], '2026-12-06').filas;
    assert.equal(filas.find(f => f.idPartida === 1).programada, true);
    assert.equal(filas.find(f => f.idPartida === 2).programada, false);
});
test('varios reportes del mismo día conservan el avance acumulado mayor sin depender del orden', async () => {
    const {construirCronograma} = await modulo;
    const avances = [80, 20, 50].map(porcentajeAvance => ({idPartida: 1, fechaReporte: '2026-12-05', porcentajeAvance}));
    assert.equal(construirCronograma(obra, [partida], avances, '2026-12-07').filas[0].avance, 80);
});
test('formatea etiquetas de dependencia con lag positivo, cero y negativo', async () => {
    const {etiquetaDependencia} = await modulo;
    assert.equal(etiquetaDependencia({tipo: 'FS', desfaseDias: 0}), 'FS');
    assert.equal(etiquetaDependencia({tipo: 'SS', desfaseDias: 2}), 'SS+2');
    assert.equal(etiquetaDependencia({tipo: 'FF', desfaseDias: -1}), 'FF-1');
});
