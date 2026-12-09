const {test} = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');

const raiz = path.resolve(__dirname, '..');
const fuente = fs.readFileSync(path.join(raiz, 'src/main/resources/static/js/capabilities/notificaciones/telegram.js'), 'utf8');

function preparar(respuestas, opciones = {}) {
    const contexto = vm.createContext({});
    vm.runInContext(fuente.replace('export function', 'function'), contexto);
    const elementos = {};
    const documento = {
        getElementById: id => elementos[id] ??= {
            textContent: '', atributos: {}, ocultos: true,
            classList: {toggle(_clase, oculto) { elementos[id].ocultos = oculto; }},
            setAttribute(n, v) { this.atributos[n] = v; },
            removeAttribute(n) { delete this.atributos[n]; }
        }
    };
    const llamadas = [];
    const api = async (ruta, opciones) => {
        llamadas.push([opciones?.method ?? 'GET', ruta, opciones?.body]);
        return respuestas.shift();
    };
    contexto.iniciarAvisosTelegram({api, documento, ...opciones});
    return {elementos, llamadas};
}

test('vincular no envia identificadores y solo enlaza a Telegram', async () => {
    const {elementos, llamadas} = preparar([
        {disponible: true, vinculado: false},
        {url: 'https://t.me/sigoc_bot?start=abc'}
    ]);
    await elementos.btnAvisos.onclick();
    assert.equal(elementos.btnAvisosVincular.ocultos, false);
    assert.equal(elementos.btnAvisosPrueba.ocultos, true);
    await elementos.btnAvisosVincular.onclick();
    assert.equal(elementos.avisosEnlace.atributos.href, 'https://t.me/sigoc_bot?start=abc');
    assert.deepEqual(llamadas, [
        ['GET', '/api/notificaciones/vinculo', undefined],
        ['POST', '/api/notificaciones/vinculo', undefined]
    ]);
});

test('un enlace ajeno a Telegram no se muestra', async () => {
    const {elementos} = preparar([{disponible: true, vinculado: false}, {url: 'javascript:alert(1)'}]);
    await elementos.btnAvisos.onclick();
    await elementos.btnAvisosVincular.onclick();
    assert.equal(elementos.avisosEnlace.atributos.href, undefined);
    assert.equal(elementos.avisosEstado.textContent, 'El enlace recibido no es válido.');
});

test('sin servicio configurado no ofrece acciones', async () => {
    const {elementos} = preparar([{disponible: false, vinculado: false}]);
    await elementos.btnAvisos.onclick();
    assert.equal(elementos.btnAvisosVincular.ocultos, true);
    assert.match(elementos.avisosEstado.textContent, /no están configurados/);
});

test('solo quien puede ve el envio de alertas, y el boton informa cuantas salieron', async () => {
    const sinPermiso = preparar([{disponible: true, vinculado: true}]);
    await sinPermiso.elementos.btnAvisos.onclick();
    assert.equal(sinPermiso.elementos.btnAvisosAlertas.ocultos, true);

    const {elementos, llamadas} = preparar([{disponible: true, vinculado: true}, {encolados: 3}], {puedeEnviarAlertas: true});
    await elementos.btnAvisos.onclick();
    assert.equal(elementos.btnAvisosAlertas.ocultos, false);
    await elementos.btnAvisosAlertas.onclick();
    assert.deepEqual(llamadas.at(-1), ['POST', '/api/notificaciones/alertas', undefined]);
    assert.match(elementos.avisosEstado.textContent, /^3 aviso/);
});
