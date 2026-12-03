const {test} = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const crypto = require('node:crypto');
const baseline = require('./fixtures/fase3-graphics-baseline.json');
const modulo = nombre => import('data:text/javascript;base64,' + Buffer.from(fs.readFileSync(path.join(__dirname, '../src/main/resources/static/js/' + nombre), 'utf8')).toString('base64'));

async function graficos() {
    const [g, p] = await Promise.all([modulo('capabilities/reportes/graficos.js'), modulo('core/presentacion.js')]);
    return g.crearGraficos({esc: p.crearPresentacion({getElementById: () => ({})}).esc});
}

for (const caso of baseline.casos) test('grafico ' + caso.tipo + ' conserva indices, escala y escape de la version publicada', async () => {
    const {renderReporteSvg} = await graficos();
    const html = renderReporteSvg(caso.tipo, {filas: caso.filas});
    assert.equal(crypto.createHash('sha256').update(html).digest('hex'), caso.sha256);
});
test('los cinco graficos mantienen su estado vacio', async () => {
    const g = await graficos();
    for (const caso of baseline.casos) assert.match(g.renderReporteSvg(caso.tipo, {filas: []}), /Sin datos para graficar/);
});
test('el catalogo de graficos permanece cerrado', async () => {
    const g = await graficos();
    assert.equal(g.renderReporteSvg('DESCONOCIDO', {filas: [[1]]}), '');
});
