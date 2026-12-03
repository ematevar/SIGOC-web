const {test} = require('node:test');
const assert = require('node:assert/strict');
const {bootstrap, entorno, cargarModulo} = require('./fixtures/entorno-fase3.cjs');

for (const fallo of [false, true]) test(`una respuesta ${fallo ? 'fallida' : 'correcta'} tardia no pisa el modulo actual`, async () => {
    let retener = false, liberar;
    const env = await bootstrap({
        responder: async url => {
            if (retener && url === '/api/obras') return new Promise(resolve => {
                liberar = () => resolve({status: fallo ? 500 : 200, body: fallo ? {mensaje: 'Error anterior'} : []});
            });
            return {status: 200, body: []};
        }
    });
    retener = true;
    const anterior = env.aplicacion.seleccionarModulo('OBRAS');
    assert.equal(typeof liberar, 'function');
    await env.aplicacion.seleccionarModulo('MATERIALES');
    liberar();
    await anterior;
    assert.equal(env.nodes.get('viewTitle').textContent, 'Materiales y Stock');
    assert.match(env.nodes.get('moduleContainer').innerHTML, /Inventario de Materiales/);
    assert.doesNotMatch(env.nodes.get('globalAlert').textContent, /Error anterior/);
});

test('la fecha de negocio conserva el dia de Lima antes de su medianoche', async () => {
    for (const [instante, esperado] of [['2026-12-02T01:00:00Z', '2026-12-01'], ['2026-12-02T05:00:00Z', '2026-12-02']]) {
        class Fecha extends Date {
            constructor(...args) {
                super(...(args.length ? args : [instante]));
            }
        }

        const env = entorno({DateImpl: Fecha});
        const modulo = await cargarModulo(env.context, '/js/core/presentacion.js');
        await modulo.evaluate();
        assert.equal(modulo.namespace.crearPresentacion(env.context.document).hoyIso(), esperado);
    }
});
