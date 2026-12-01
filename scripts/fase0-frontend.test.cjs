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
const modulosPorContexto = new WeakMap();
async function cargarModulo(context, url) {
    let cache = modulosPorContexto.get(context);
    if (!cache) { cache = new Map(); modulosPorContexto.set(context, cache); }
    const id = url.split('?')[0];
    if (cache.has(id)) return cache.get(id);
    const modulo = new vm.SourceTextModule(fs.readFileSync(path.join(staticRoot, id.replace(/^\//, '')), 'utf8'), {
        context, identifier: id,
        importModuleDynamically: async (spec, origen) => {
            const child = await cargarModulo(context, path.posix.resolve(path.posix.dirname(origen.identifier), spec));
            if (child.status === 'linked') await child.evaluate(); return child;
        }
    });
    cache.set(id, modulo);
    await modulo.link((spec, origen) => cargarModulo(context, path.posix.resolve(path.posix.dirname(origen.identifier), spec)));
    return modulo;
}
async function cargar(context, url) {
    return vm.runInContext(fs.readFileSync(path.join(staticRoot, url.replace(/^\//, '')), 'utf8'), context, {
        filename: url, importModuleDynamically: async spec => {
            const modulo = await cargarModulo(context, path.posix.resolve(path.posix.dirname(url), spec));
            if (modulo.status === 'linked') await modulo.evaluate(); return modulo;
        }
    });
}
async function transporte(e) {
    const modulo = await cargarModulo(e.context, '/js/core/api-client.js');
    await modulo.evaluate();
    e.api = modulo.namespace.crearApi({ fetchImpl:e.context.fetch, leerCsrf:()=>e.context.document.body.dataset.csrf,
        sesionExpirada:()=>{e.context.window.location.href='/login';} });
}
async function bootstrap(options) {
    const env = entorno(options);
    const html = fs.readFileSync(path.join(root, 'src/main/resources/templates/index.html'), 'utf8');
    const scripts = [...html.matchAll(/<script[^>]*\ssrc="(\/js\/[^\"]+)"/g)].map(x => x[1]);
    let aplicacion;
    for (const script of scripts) {
        if (html.includes('type="module"')) {
            const modulo = await cargarModulo(env.context,script);await modulo.evaluate();aplicacion=await modulo.namespace.arranque;
        } else await cargar(env.context,script);
    }
    if (!aplicacion) aplicacion=await vm.runInContext('arranque',env.context);
    return { ...env, scripts, aplicacion };
}

test('el arranque inicializa DOM, sesion, catalogo y renderizadores sin errores', async () => {
    const e = await bootstrap();
    assert.deepEqual(e.scripts,['/js/bootstrap.js?v=fase3']);
    assert.deepEqual(e.errors, []);
    assert.ok(e.requests.some(r => r.url === '/api/obras'));
    assert.equal(e.nodes.get('viewTitle').textContent, 'Panel Principal');
    const modulos=e.aplicacion.modulos;
    const ids=modulos.map(m=>m.id);
    assert.equal(ids.length,18);assert.equal(new Set(ids).size,18);
    if(modulos.some(m=>'render' in m))for(const m of modulos)assert.equal(typeof m.render,'function',m.id);
    assert.equal(e.nodes.get('sidebarNav').children.length,modulos.filter(m=>m.roles.includes('CONTADOR')).length);
});

test('la clave inicial impide cargar un modulo antes del cambio obligatorio', async () => {
    const e = await bootstrap({ cambio: true });
    assert.deepEqual(e.errors, []); assert.equal(e.requests.length, 0);
    assert.match(e.nodes.get('moduleContainer').innerHTML, /Debes cambiar la contraseña/);
    assert.equal(e.nodes.get('modalClave').classList.contains('hidden'), false);
});

test('POST preserva credenciales, CSRF y serializacion JSON', async () => {
    const e = entorno(); await transporte(e);
    await e.api('/api/compras', {method:'POST',body:{cantidad:2}});
    const opts = e.requests[0].options;
    assert.equal(opts.credentials, 'same-origin'); assert.equal(opts.headers['X-CSRF-TOKEN'], 'csrf-f0');
    assert.equal(opts.headers['Content-Type'], 'application/json'); assert.equal(opts.body, '{"cantidad":2}');
});

test('GET no agrega CSRF y 204 devuelve null', async () => {
    const e = entorno({ respuesta: { status: 204, body: '' } }); await transporte(e);
    assert.equal(await e.api('/api/materiales'), null);
    assert.equal(e.requests[0].options.headers['X-CSRF-TOKEN'], undefined);
});

test('401 redirige al login y propaga sesion expirada', async () => {
    const e = entorno({ respuesta: { status: 401, body: {} } }); await transporte(e);
    await assert.rejects(e.api('/api/compras'), /Sesión expirada/);
    assert.equal(e.context.window.location.href, '/login');
});

test('422 preserva el mensaje del backend', async () => {
    const e = entorno({ respuesta: { status: 422, body: { mensaje: 'Pago rechazado F0' } } }); await transporte(e);
    await assert.rejects(e.api('/api/public/pagos/token/simulada'), /Pago rechazado F0/);
});

test('error no JSON conserva el fallback HTTP', async () => {
    const e = entorno({ respuesta: { status: 503, body: '<html>Temporal</html>' } }); await transporte(e);
    await assert.rejects(e.api('/api/compras'), /Error HTTP 503/);
});
