const {test} = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const source = fs.readFileSync(path.join(__dirname, '../src/main/resources/static/js/core/crear-transporte.js'), 'utf8');
const transporte = import('data:text/javascript;base64,' + Buffer.from(source).toString('base64'));
const respuesta = () => ({status: 204, ok: true, text: async () => ''});
test('el transporte funciona sin document, window ni sesion global', async () => {
    const {crearApi} = await transporte;
    let url;
    const api = crearApi({
        fetchImpl: async u => {
            url = u;
            return respuesta();
        }
    });
    assert.equal(await api('/sin-dom'), null);
    assert.equal(url, '/sin-dom');
});
test('el token se consulta en cada comando tras una renovacion de sesion', async () => {
    const {crearApi} = await transporte;
    let token = 'primero';
    const solicitudes = [];
    const api = crearApi({
        leerCsrf: () => token, fetchImpl: async (u, o) => {
            solicitudes.push(o);
            return respuesta();
        }
    });
    await api('/comando', {method: 'POST'});
    token = 'renovado';
    await api('/comando', {method: 'PATCH'});
    assert.deepEqual(solicitudes.map(o => o.headers['X-CSRF-TOKEN']), ['primero', 'renovado']);
});
test('serializar un comando no modifica las opciones del llamador', async () => {
    const {crearApi} = await transporte;
    const body = {dato: 7};
    const headers = {'X-Traza': 'f3'};
    const options = {method: 'POST', body, headers};
    const api = crearApi({fetchImpl: async () => respuesta()});
    await api('/comando', options);
    assert.strictEqual(options.body, body);
    assert.strictEqual(options.headers, headers);
    assert.deepEqual(headers, {'X-Traza': 'f3'});
});
