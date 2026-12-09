const {test} = require('node:test');
const assert = require('node:assert/strict');
const path = require('node:path');
const {pathToFileURL} = require('node:url');
const js = path.resolve(__dirname, '../src/main/resources/static/js');
const cargar = ruta => import(pathToFileURL(path.join(js, ruta)).href);

test('el transporte envia FormData sin serializarlo y conserva el CSRF', async () => {
    const {crearApi} = await cargar('core/crear-transporte.js');
    let enviado;
    const api = crearApi({
        leerCsrf: () => 'csrf-prueba',
        fetchImpl: async (url, opciones) => { enviado = opciones; return {status: 204, ok: true}; }
    });
    const cuerpo = new FormData();
    cuerpo.append('archivo', new Blob(['x']), 'factura.jpg');
    await api('/api/ia/facturas/lecturas', {method: 'POST', body: cuerpo});
    assert.equal(enviado.body, cuerpo);
    assert.equal(enviado.headers['Content-Type'], undefined);
    assert.equal(enviado.headers['X-CSRF-TOKEN'], 'csrf-prueba');
});

test('un archivo pequeno se envia sin cambios y un PDF grande se rechaza', async () => {
    const {prepararArchivo, BYTES_MAXIMOS} = await cargar('capabilities/abastecimiento/factura-ia.js');
    const pequeno = {size: 10, type: 'application/pdf'};
    assert.equal(await prepararArchivo(pequeno), pequeno);
    await assert.rejects(prepararArchivo({size: BYTES_MAXIMOS + 1, type: 'application/pdf'}), /2 MB/);
});

test('sin sugerencia la propuesta obliga a elegir proveedor', async () => {
    const {aplicarPropuesta} = await cargar('capabilities/abastecimiento/factura-ia.js');
    const nodo = () => ({value: '', children: [], classList: {toggle() {}}, querySelector: () => null,
        prepend(x) { this.children.unshift(x); }, replaceChildren(...x) { this.children = x; }});
    const campos = Object.fromEntries(['coProv', 'coTipo', 'coNum', 'coFecha', 'coAvisosIa'].map(id => [id, nodo()]));
    const documento = {getElementById: id => campos[id], createElement: () => ({})};
    aplicarPropuesta.formulario({idProveedor: null, numeroComprobante: 'F001-9', items: [],
        advertencias: ['<img src=x onerror=alert(1)>']}, documento, nodo(), () => assert.fail('sin items'));
    assert.equal(campos.coProv.required, true);
    assert.equal(campos.coProv.value, '');
    assert.equal(campos.coNum.value, 'F001-9');
    assert.equal(campos.coAvisosIa.children[0].textContent, '<img src=x onerror=alert(1)>');
});

for (const [verificacionQr, advertencias, esperada] of [
    ['COINCIDE', [], 'alert-success'],
    ['COINCIDE', ['Revisa la fecha'], 'alert-warning'],
    ['NO_COINCIDE', [], 'alert-error'],
]) test(`el aviso del QR ${verificacionQr} con ${advertencias.length} advertencia(s) usa ${esperada}`, async () => {
    const {aplicarPropuesta} = await cargar('capabilities/abastecimiento/factura-ia.js');
    const clases = new Set();
    const nodo = () => ({value: '', classList: {toggle: (c, si) => si ? clases.add(c) : clases.delete(c)},
        querySelector: () => null, prepend() {}, replaceChildren() {}});
    const campos = Object.fromEntries(['coProv', 'coTipo', 'coNum', 'coFecha', 'coAvisosIa'].map(id => [id, nodo()]));
    const documento = {getElementById: id => campos[id], createElement: () => ({})};
    clases.clear();
    aplicarPropuesta.formulario({idProveedor: 1, items: [], verificacionQr, advertencias}, documento, nodo(), () => {});
    assert.deepEqual([...clases].filter(c => c.startsWith('alert-')), [esperada]);
});
