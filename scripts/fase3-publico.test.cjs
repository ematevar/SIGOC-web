const {test} = require('node:test');
const assert = require('node:assert/strict');
const vm = require('node:vm');
const fs = require('node:fs');
const path = require('node:path');
const source = fs.readFileSync(path.join(__dirname, '../src/main/resources/static/js/pago-publico.js'), 'utf8');

async function portal({pendiente = true, token = false, rechazo = false} = {}) {
    const nodes = new Map(), requests = [], errors = [];
    let lecturas = 0;
    const nodo = () => {
        const clases = new Set(['hidden']);
        return {
            textContent: '',
            className: '',
            value: '',
            disabled: false,
            children: [],
            classList: {add: c => clases.add(c), remove: c => clases.delete(c), contains: c => clases.has(c)},
            append(...xs) {
                this.children.push(...xs);
            },
            appendChild(x) {
                this.children.push(x);
            },
            replaceChildren() {
                this.children = [];
            }
        };
    };
    const document = {
        getElementById(id) {
            if (!nodes.has(id)) nodes.set(id, nodo());
            return nodes.get(id);
        }, createElement: nodo
    };
    const fetch = async (url, opts = {}) => {
        requests.push({url, method: opts.method || 'GET'});
        if (opts.method === 'POST') return {ok: false, json: async () => ({mensaje: 'Captura desconocida de prueba'})};
        lecturas++;
        return {
            ok: true, json: async () => ({
                estado: pendiente || (!rechazo && lecturas > 1) ? 'PENDIENTE_CAPTURA' : 'EMITIDO',
                pagado: false,
                expirado: false,
                bloqueado: false,
                intentosRestantes: 5,
                paypalHabilitado: true,
                totalPen: 118,
                montoUsdEstimado: 31.47,
                tipoCambioUsdPen: 3.75
            })
        };
    };
    const context = vm.createContext({
        document,
        fetch,
        URLSearchParams,
        window: {location: {pathname: '/pago/prueba', search: token ? '?paypalResultado=ok&token=ORD-PRUEBA' : ''}},
        console: {error: e => errors.push(String(e))}
    });
    vm.runInContext(source, context);
    await new Promise(setImmediate);
    assert.deepEqual(errors, []);
    return {nodes, requests};
}

for (const token of [false, true]) test('una reserva pendiente oculta metodos y no recaptura' + (token ? ' al regresar con token' : ''), async () => {
    const e = await portal({token});
    assert.equal(e.nodes.get('pubMetodosCard').classList.contains('hidden'), true);
    assert.match(e.nodes.get('pubAlerta').textContent, /captura pendiente/i);
    assert.equal(e.requests.filter(r => r.method === 'POST').length, 0);
});
test('una captura que termina desconocida consulta estado sin repetir el comando', async () => {
    const e = await portal({pendiente: false, token: true});
    assert.equal(e.requests.filter(r => r.method === 'POST').length, 1);
    assert.equal(e.requests.filter(r => r.method === 'GET').length, 2);
    assert.equal(e.nodes.get('pubMetodosCard').classList.contains('hidden'), true);
});
test('un resultado definitivo con comprobante emitido conserva la posibilidad de reintento', async () => {
    const e = await portal({pendiente: false, token: true, rechazo: true});
    assert.equal(e.requests.filter(r => r.method === 'POST').length, 1);
    assert.equal(e.nodes.get('pubMetodosCard').classList.contains('hidden'), false);
});
