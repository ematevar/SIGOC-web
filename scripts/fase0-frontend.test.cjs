// Caracterizacion del JS real con DOM minimo; no sustituye un navegador visual.
const { test } = require('node:test');
const assert = require('node:assert/strict');
const vm = require('node:vm');
const fs = require('node:fs');
const path = require('node:path');
const root = path.resolve(__dirname, '..');
const staticRoot = path.join(root, 'src/main/resources/static');

function nodo() {
    const classes = new Set(['hidden']);
    let html = '';
    return {
        children: [], dataset: {}, style: {}, textContent: '', value: '',
        get innerHTML() { return html; },
        set innerHTML(value) { html = value; this.children = []; },
        classList: { add: (...xs) => xs.forEach(x => classes.add(x)), remove: (...xs) => xs.forEach(x => classes.delete(x)),
            contains: x => classes.has(x), toggle: (x, value) => value ? classes.add(x) : classes.delete(x) },
        appendChild(x) { this.children.push(x); return x; }, append(...xs) { this.children.push(...xs); },
        replaceChildren(...xs) { this.children = xs; }, addEventListener() {},
        querySelectorAll() { return []; }, setAttribute() {}, reset() {}, focus() {}
    };
}
function entorno({ cambio = false, respuesta = { status: 200, body: [] } } = {}) {
    const nodes = new Map();
    const errors = []; const requests = [];
    const document = {
        body: { dataset: { username: 'cont', nombre: 'Contador', rol: 'CONTADOR', csrf: 'csrf-f0', cambioClave: String(cambio) } },
        getElementById(id) { if (!nodes.has(id)) nodes.set(id, nodo()); return nodes.get(id); },
        createElement: () => nodo(), querySelectorAll: () => []
    };
    const context = vm.createContext({ document, window: { location: { href: '', origin: 'http://localhost' } },
        console: { error: (...xs) => errors.push(xs.join(' ')), log() {} },
        URLSearchParams, setTimeout, clearTimeout,
        fetch: async (url, options) => {
            requests.push({ url, options });
            return { status: respuesta.status, ok: respuesta.status < 400,
                text: async () => typeof respuesta.body === 'string' ? respuesta.body : JSON.stringify(respuesta.body) };
        }
    });
    return { context, nodes, errors, requests };
}
function cargar(context, url) {
    return vm.runInContext(fs.readFileSync(path.join(staticRoot, url.replace(/^\//, '')), 'utf8'), context, { filename: url });
}
async function bootstrap(options) {
    const env = entorno(options);
    const html = fs.readFileSync(path.join(root, 'src/main/resources/templates/index.html'), 'utf8');
    const scripts = [...html.matchAll(/<script[^>]*\ssrc="(\/js\/[^\"]+)"/g)].map(x => x[1]);
    for (const script of scripts) await cargar(env.context, script);
    return { ...env, scripts };
}

test('el orden clasico de scripts inicializa DOM, sesion y renderizadores sin errores', async () => {
    const e = await bootstrap();
    assert.deepEqual(e.scripts, ['/js/core/api-client.js', '/js/views/obras-view.js', '/js/views/almacen-personal-view.js',
        '/js/views/finanzas-pagos-view.js', '/js/views/auditoria-view.js', '/js/app.js']);
    assert.deepEqual(e.errors, []);
    assert.ok(e.requests.some(r => r.url === '/api/obras'));
    assert.equal(e.nodes.get('viewTitle').textContent, 'Panel Principal');
    const ids = JSON.parse(vm.runInContext('JSON.stringify(MODULOS.map(m => m.id))', e.context));
    assert.equal(ids.length, 18); assert.equal(new Set(ids).size, 18);
    const app = fs.readFileSync(path.join(staticRoot, 'js/app.js'), 'utf8');
    const cases = [...app.matchAll(/case '([^']+)': await (\w+)\(/g)];
    assert.deepEqual(cases.map(x => x[1]).sort(), [...ids].sort());
    for (const item of cases) assert.equal(vm.runInContext(`typeof ${item[2]}`, e.context), 'function');
    const visibles = vm.runInContext('MODULOS.filter(m => m.roles.includes(sesion.rol)).length', e.context);
    assert.equal(e.nodes.get('sidebarNav').children.length, visibles);
});

test('la clave inicial impide cargar un modulo antes del cambio obligatorio', async () => {
    const e = await bootstrap({ cambio: true });
    assert.deepEqual(e.errors, []); assert.equal(e.requests.length, 0);
    assert.match(e.nodes.get('moduleContainer').innerHTML, /Debes cambiar la contraseña/);
    assert.equal(e.nodes.get('modalClave').classList.contains('hidden'), false);
});

test('POST preserva credenciales, CSRF y serializacion JSON', async () => {
    const e = entorno(); cargar(e.context, '/js/core/api-client.js');
    await vm.runInContext("api('/api/compras', {method:'POST',body:{cantidad:2}})", e.context);
    const opts = e.requests[0].options;
    assert.equal(opts.credentials, 'same-origin'); assert.equal(opts.headers['X-CSRF-TOKEN'], 'csrf-f0');
    assert.equal(opts.headers['Content-Type'], 'application/json'); assert.equal(opts.body, '{"cantidad":2}');
});

test('GET no agrega CSRF y 204 devuelve null', async () => {
    const e = entorno({ respuesta: { status: 204, body: '' } }); cargar(e.context, '/js/core/api-client.js');
    assert.equal(await vm.runInContext("api('/api/materiales')", e.context), null);
    assert.equal(e.requests[0].options.headers['X-CSRF-TOKEN'], undefined);
});

test('401 redirige al login y propaga sesion expirada', async () => {
    const e = entorno({ respuesta: { status: 401, body: {} } }); cargar(e.context, '/js/core/api-client.js');
    await assert.rejects(vm.runInContext("api('/api/compras')", e.context), /Sesión expirada/);
    assert.equal(e.context.window.location.href, '/login');
});

test('422 preserva el mensaje del backend', async () => {
    const e = entorno({ respuesta: { status: 422, body: { mensaje: 'Pago rechazado F0' } } }); cargar(e.context, '/js/core/api-client.js');
    await assert.rejects(vm.runInContext("api('/api/public/pagos/token/simulada')", e.context), /Pago rechazado F0/);
});

test('error no JSON conserva el fallback HTTP', async () => {
    const e = entorno({ respuesta: { status: 503, body: '<html>Temporal</html>' } }); cargar(e.context, '/js/core/api-client.js');
    await assert.rejects(vm.runInContext("api('/api/compras')", e.context), /Error HTTP 503/);
});
