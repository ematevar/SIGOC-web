const {test} = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');

const raiz = path.resolve(__dirname, '..');
const fuente = fs.readFileSync(path.join(raiz, 'src/main/resources/static/js/capabilities/reportes/inteligentes.js'), 'utf8');

function nodo() {
    return {
        textContent: '', value: 'ANOMALIAS', hijos: [],
        append(...n) { this.hijos.push(...n); },
        replaceChildren() { this.hijos = []; },
        set innerHTML(_v) { throw new Error('no se debe usar HTML'); }
    };
}

function preparar(respuesta) {
    const contexto = vm.createContext({URLSearchParams});
    vm.runInContext(fuente.replace('export function', 'function'), contexto);
    const elementos = {}, rutas = [], alertas = [], descargas = [];
    contexto.montarReportesInteligentes({
        documento: {getElementById: id => elementos[id] ??= nodo(), createElement: () => nodo()},
        api: async ruta => {
            rutas.push(ruta);
            if (respuesta instanceof Error) throw respuesta;
            return respuesta;
        },
        mostrarAlerta: t => alertas.push(t),
        descargar: u => descargas.push(u)
    });
    return {elementos, rutas, alertas, descargas};
}

test('muestra filas y notas solo como texto', async () => {
    const malicioso = '<img src=x onerror=alert(1)>';
    const {elementos, rutas} = preparar({reporte: {titulo: 'T', columnas: ['A'], filas: [[malicioso]]}, notas: [malicioso]});
    await elementos.riGenerar.onclick();
    assert.deepEqual(rutas, ['/api/reportes-inteligentes?tipo=ANOMALIAS']);
    assert.equal(elementos.riNotas.hijos[0].textContent, malicioso);
    assert.equal(elementos.riTabla.hijos[1].hijos[0].hijos[0].textContent, malicioso);
    assert.equal(elementos.riGenerar.disabled, false);
});

test('informa el error y permite reintentar', async () => {
    const {elementos, alertas} = preparar(new Error('No disponible'));
    await elementos.riGenerar.onclick();
    assert.deepEqual(alertas, ['No disponible']);
    assert.equal(elementos.riGenerar.disabled, false);
});

test('exporta en los tres formatos', () => {
    const {elementos, descargas} = preparar({});
    elementos.riPDF.onclick();
    elementos.riXLSX.onclick();
    elementos.riCSV.onclick();
    assert.deepEqual(descargas.map(u => u.split('formato=')[1]), ['PDF', 'XLSX', 'CSV']);
});
