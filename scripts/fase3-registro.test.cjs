const {test} = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const esperado = JSON.parse(fs.readFileSync(path.join(__dirname, 'fixtures/fase3-navigation-baseline.json'), 'utf8'));
const source = fs.readFileSync(path.join(__dirname, '../src/main/resources/static/js/registro.js'), 'utf8');
const registro = import('data:text/javascript;base64,' + Buffer.from(source).toString('base64'));
test('el registro conserva los 18 IDs, etiquetas y cinco perfiles de la version previa', async () => {
    const {crearRegistro} = await registro;
    const callbacks = Object.fromEntries(esperado.map(m => [m.id, () => m.id]));
    const actual = crearRegistro(callbacks);
    assert.deepEqual(actual.map(({render, ...m}) => m), esperado);
    for (const m of actual) assert.equal(m.render(), m.id);
});
test('una entrada sin renderizador falla al componer la navegacion', async () => {
    const {crearRegistro} = await registro;
    assert.throws(() => crearRegistro({}), /Falta renderizador/);
});
