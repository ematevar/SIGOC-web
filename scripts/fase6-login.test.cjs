const {test} = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');

const fuente = fs.readFileSync(path.join(__dirname, '../src/main/resources/static/js/login.js'), 'utf8');

/** Simula la página de login. Cada llamada a /api/auth/login toma la siguiente respuesta. */
async function pagina(respuestas) {
    const elementos = {};
    const nodo = () => {
        const clases = new Set(['hidden']);
        const oyentes = {};
        return {
            textContent: '', value: '', disabled: false, oyentes,
            classList: {add: c => clases.add(c), remove: c => clases.delete(c), contains: c => clases.has(c)},
            addEventListener(tipo, fn) { oyentes[tipo] = fn; },
            replaceChildren() {}
        };
    };
    const document = {getElementById: id => elementos[id] ??= nodo()};
    const envios = [];
    const location = {search: '', href: '/login'};
    const fetch = async url => {
        if (url === '/api/auth/captcha') return {ok: true, json: async () => ({})};
        envios.push(url);
        const respuesta = respuestas.shift();
        return {ok: respuesta.ok, json: async () => respuesta.cuerpo ?? {}};
    };
    vm.runInContext(fuente, vm.createContext({
        document, fetch, URLSearchParams, console,
        window: {location, addEventListener() {}}
    }));
    await new Promise(setImmediate);
    const enviar = () => elementos.loginForm.oyentes.submit({preventDefault() {}});
    return {elementos, envios, location, enviar};
}

const rechazo = {ok: false, cuerpo: {mensaje: 'El código CAPTCHA es incorrecto.'}};

test('un doble envio con credenciales correctas entra sin mostrar error', async () => {
    const p = await pagina([{ok: true}, rechazo]);
    await Promise.all([p.enviar(), p.enviar()]);
    assert.equal(p.envios.length, 1);
    assert.equal(p.location.href, '/');
    assert.equal(p.elementos.loginError.classList.contains('hidden'), true);
});

test('tras entrar el boton sigue bloqueado mientras carga la pagina siguiente', async () => {
    const p = await pagina([{ok: true}, rechazo]);
    await p.enviar();
    assert.equal(p.elementos.btnLogin.disabled, true);
    await p.enviar();
    assert.equal(p.envios.length, 1);
    assert.equal(p.elementos.loginError.classList.contains('hidden'), true);
});

test('un rechazo muestra el motivo y permite volver a intentar', async () => {
    const p = await pagina([rechazo, {ok: true}]);
    await p.enviar();
    assert.equal(p.elementos.loginError.textContent, 'El código CAPTCHA es incorrecto.');
    assert.equal(p.elementos.loginError.classList.contains('hidden'), false);
    assert.equal(p.elementos.btnLogin.disabled, false);
    await p.enviar();
    assert.equal(p.location.href, '/');
});
