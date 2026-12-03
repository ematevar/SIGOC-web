// Caracterizacion del JS real con DOM minimo; no sustituye un navegador visual.
const {test} = require('node:test');
const assert = require('node:assert/strict');
const vm = require('node:vm');
const fs = require('node:fs');
const path = require('node:path');
const root = path.resolve(__dirname, '..');
const staticRoot = path.join(root, 'src/main/resources/static');

const {bootstrap, entorno, transporte} = require('./fixtures/entorno-fase3.cjs');

test('el arranque inicializa DOM, sesion, catalogo y renderizadores sin errores', async () => {
    const e = await bootstrap();
    assert.deepEqual(e.scripts, ['/js/bootstrap.js?v=fase3']);
    assert.deepEqual(e.errors, []);
    assert.ok(e.requests.some(r => r.url === '/api/obras'));
    assert.equal(e.nodes.get('viewTitle').textContent, 'Panel Principal');
    const modulos = e.aplicacion.modulos;
    const ids = modulos.map(m => m.id);
    assert.equal(ids.length, 18);
    assert.equal(new Set(ids).size, 18);
    if (modulos.some(m => 'render' in m)) for (const m of modulos) assert.equal(typeof m.render, 'function', m.id);
    assert.equal(e.nodes.get('sidebarNav').children.length, modulos.filter(m => m.roles.includes('CONTADOR')).length);
});

test('la clave inicial impide cargar un modulo antes del cambio obligatorio', async () => {
    const e = await bootstrap({cambio: true});
    assert.deepEqual(e.errors, []);
    assert.equal(e.requests.length, 0);
    assert.match(e.nodes.get('moduleContainer').innerHTML, /Debes cambiar la contraseña/);
    assert.equal(e.nodes.get('modalClave').classList.contains('hidden'), false);
});

test('POST preserva credenciales, CSRF y serializacion JSON', async () => {
    const e = entorno();
    await transporte(e);
    await e.api('/api/compras', {method: 'POST', body: {cantidad: 2}});
    const opts = e.requests[0].options;
    assert.equal(opts.credentials, 'same-origin');
    assert.equal(opts.headers['X-CSRF-TOKEN'], 'csrf-f0');
    assert.equal(opts.headers['Content-Type'], 'application/json');
    assert.equal(opts.body, '{"cantidad":2}');
});

test('GET no agrega CSRF y 204 devuelve null', async () => {
    const e = entorno({respuesta: {status: 204, body: ''}});
    await transporte(e);
    assert.equal(await e.api('/api/materiales'), null);
    assert.equal(e.requests[0].options.headers['X-CSRF-TOKEN'], undefined);
});

test('401 redirige al login y propaga sesion expirada', async () => {
    const e = entorno({respuesta: {status: 401, body: {}}});
    await transporte(e);
    await assert.rejects(e.api('/api/compras'), /Sesión expirada/);
    assert.equal(e.context.window.location.href, '/login');
});

test('422 preserva el mensaje del backend', async () => {
    const e = entorno({respuesta: {status: 422, body: {mensaje: 'Pago rechazado F0'}}});
    await transporte(e);
    await assert.rejects(e.api('/api/public/pagos/token/simulada'), /Pago rechazado F0/);
});

test('error no JSON conserva el fallback HTTP', async () => {
    const e = entorno({respuesta: {status: 503, body: '<html>Temporal</html>'}});
    await transporte(e);
    await assert.rejects(e.api('/api/compras'), /Error HTTP 503/);
});
