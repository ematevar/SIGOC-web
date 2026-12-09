const {test} = require('node:test');
const assert = require('node:assert/strict');
const path = require('node:path');
const {pathToFileURL} = require('node:url');
const cargar = () => import(pathToFileURL(path.resolve(__dirname, '../src/main/resources/static/js/core/validacion.js')).href);

const campo = (id, value, extra = {}) => ({id, value, dataset: {}, type: 'text', ...extra});
const documento = (campos = {}) => ({getElementById: id => campos[id] ?? null});

test('DNI, RUC y teléfono aceptan solo el formato peruano', async () => {
    const {FORMATOS} = await cargar();
    assert.equal(FORMATOS.dni.valido('73456789'), true);
    for (const malo of ['7345678', '734567890', '7345678a', '00000000']) assert.equal(FORMATOS.dni.valido(malo), false, malo);
    assert.equal(FORMATOS.ruc.valido('20609998888'), true);
    assert.equal(FORMATOS.ruc.valido('10456789012'), true);
    for (const malo of ['30609998888', '2060999888', '2060999888A']) assert.equal(FORMATOS.ruc.valido(malo), false, malo);
    assert.equal(FORMATOS.telefono.valido('952123456'), true);
    assert.equal(FORMATOS.telefono.valido('95-1234'), false);
});

test('al escribir se conservan solo dígitos hasta el largo permitido', async () => {
    const {soloDigitos} = await cargar();
    assert.equal(soloDigitos('12ab34-56 789', 8), '12345678');
    assert.equal(soloDigitos(null, 8), '');
});

test('el documento del cliente sigue al tipo elegido', async () => {
    const {formatoDe, errorPropio} = await cargar();
    const tipo = {value: 'DNI'};
    const doc = campo('clDoc', '123');
    assert.equal(formatoDe(doc, documento({clTipo: tipo})), 'dni');
    assert.match(errorPropio(doc, documento({clTipo: tipo})), /DNI debe tener exactamente 8 números/);
    tipo.value = 'RUC';
    assert.match(errorPropio(campo('clDoc', '12345678901'), documento({clTipo: tipo})), /RUC/);
});

test('rechaza montos negativos salvo permiso explícito y fechas de fin anteriores', async () => {
    const {errorPropio} = await cargar();
    assert.match(errorPropio(campo('coCant', '-5', {type: 'number'}), documento()), /positivo/);
    assert.equal(errorPropio(campo('ganttDepDesfase', '-2', {type: 'number', dataset: {permiteNegativo: ''}}), documento()), null);
    const inicio = {value: '2026-12-10'};
    assert.match(errorPropio(campo('obFin', '2026-12-01', {type: 'date'}), documento({obIni: inicio})), /anterior/);
    assert.equal(errorPropio(campo('obFin', '2026-12-10', {type: 'date'}), documento({obIni: inicio})), null);
});

test('mensajes nativos en lenguaje humano', async () => {
    const {mensajeNativo} = await cargar();
    assert.equal(mensajeNativo({validity: {valueMissing: true}}), 'Este campo es obligatorio.');
    assert.equal(mensajeNativo({validity: {rangeUnderflow: true}, min: '0.01'}), 'Ingresa un valor mayor que cero.');
    assert.equal(mensajeNativo({validity: {stepMismatch: true}, step: '0.01'}), 'Usa como máximo 2 decimales.');
});

test('un segundo envío mientras responde el servidor se descarta y el botón se libera al terminar', async () => {
    const {instalarValidacion} = await cargar();
    const oyentes = {};
    const doc = {addEventListener: (tipo, fn) => { oyentes[tipo] = fn; }, getElementById: () => null, createElement: () => ({})};
    const boton = {disabled: false, dataset: {}, classList: {add() {}, remove() {}}};
    const atributos = {};
    const form = {tagName: 'FORM', hasAttribute: () => false, querySelectorAll: sel => sel.includes('button') ? [boton] : [],
        setAttribute: (n, v) => { atributos[n] = v; }, removeAttribute: n => { delete atributos[n]; }};
    let terminar;
    const api = instalarValidacion(doc, {espera: 0})(() => new Promise(r => { terminar = r; }));
    const evento = () => ({target: form, detenido: false, preventDefault() {}, stopImmediatePropagation() { this.detenido = true; }});
    const primero = evento();
    oyentes.submit(primero);
    const solicitud = api('/api/x');
    assert.equal(primero.detenido, false);
    assert.equal(boton.disabled, true);
    const segundo = evento();
    oyentes.submit(segundo);
    assert.equal(segundo.detenido, true);
    terminar('ok');
    assert.equal(await solicitud, 'ok');
    await new Promise(r => setTimeout(r, 5));
    assert.equal(boton.disabled, false);
    assert.equal(atributos['aria-busy'], undefined);
});
