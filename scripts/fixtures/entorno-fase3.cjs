// Caracterizacion del JS real con DOM minimo; no sustituye un navegador visual.
const vm = require('node:vm');
const fs = require('node:fs');
const path = require('node:path');
const root = path.resolve(__dirname, '../..');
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
function entorno({ cambio = false, respuesta = { status: 200, body: [] }, responder, DateImpl=Date } = {}) {
    const nodes = new Map();
    const errors = []; const requests = [];
    const document = {
        documentElement:{style:{}},
        body: { dataset: { username: 'cont', nombre: 'Contador', rol: 'CONTADOR', csrf: 'csrf-f0', cambioClave: String(cambio) } },
        getElementById(id) { if (!nodes.has(id)) nodes.set(id, nodo()); return nodes.get(id); },
        createElement: () => nodo(), querySelectorAll: () => []
    };
    const context = vm.createContext({ document, window: { location: { href: '', origin: 'http://localhost' } },
        console: { error: (...xs) => errors.push(xs.join(' ')), log() {} },
        navigator:{userAgent:'SIGOC unit test'},
        URLSearchParams, setTimeout, clearTimeout, Date:DateImpl,
        fetch: async (url, options) => {
            requests.push({ url, options });
            const elegida=responder?await responder(url,options):respuesta;
            return { status: elegida.status, ok: elegida.status < 400,
                text: async () => typeof elegida.body === 'string' ? elegida.body : JSON.stringify(elegida.body) };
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
    if (id === '/js/core/dom-seguro.js') {
        const mock = new vm.SyntheticModule(['montarHtmlSeguro'], function () {
            this.setExport('montarHtmlSeguro', (destino, contenido) => { destino.innerHTML = contenido; });
        }, {context, identifier: id});
        const carga=Promise.resolve(mock.link(() => {})).then(()=>mock); cache.set(id,carga); return carga;
    }
    const modulo = new vm.SourceTextModule(fs.readFileSync(path.join(staticRoot, id.replace(/^\//, '')), 'utf8'), {
        context, identifier: id,
        importModuleDynamically: async (spec, origen) => {
            const child = await cargarModulo(context, path.posix.resolve(path.posix.dirname(origen.identifier), spec));
            if (child.status === 'linked') await child.evaluate(); return child;
        }
    });
    // Compartir la promesa completa: un import concurrente no debe recibir un módulo aún enlazándose.
    const carga=modulo.link((spec, origen) => cargarModulo(context, path.posix.resolve(path.posix.dirname(origen.identifier), spec))).then(()=>modulo);
    cache.set(id,carga);
    return carga;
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


module.exports={bootstrap,entorno,transporte,cargarModulo};
