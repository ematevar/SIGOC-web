const {chromium} = require('playwright');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const baseline = require('./fixtures/fase3-navigation-baseline.json');
const base = process.env.SIGOC_BROWSER_BASE_URL;
assert.match(base || '', /^http:\/\/127\.0\.0\.1:\d+$/);
const informe = {passed: false, browser_closed: false, scenarios: [], page_errors: [], api_errors: [], assets: []};
let browser;

function guardarInforme() {
    fs.mkdirSync('target', {recursive: true});
    fs.writeFileSync('target/fase3-browser.json', JSON.stringify(informe, null, 2) + '\n');
}

async function escenario(nombre, fn) {
    const inicio = Date.now();
    informe.active_scenario = nombre;
    guardarInforme();
    console.log('START ' + nombre);
    let timer;
    try {
        await Promise.race([fn(), new Promise((_, reject) => {
            timer = setTimeout(() => reject(new Error('Timeout de escenario: ' + nombre)), 45000);
        })]);
        informe.scenarios.push({name: nombre, passed: true, ms: Date.now() - inicio});
        console.log('PASS ' + nombre);
    } catch (e) {
        informe.scenarios.push({name: nombre, passed: false, error: String(e)});
        throw e;
    } finally {
        clearTimeout(timer);
        guardarInforme();
    }
}

async function nuevaPagina(context) {
    const page = await context.newPage();
    await page.route('**/*', route => {
        const request=route.request();const url=new URL(request.url());
        if(request.isNavigationRequest() && /^https?:$/.test(url.protocol) && url.origin!==base) {
            informe.page_errors.push('Navegación fuera del servidor aislado de pruebas');
            return route.abort();
        }
        return route.continue();
    });
    page.setDefaultTimeout(12000);
    page.setDefaultNavigationTimeout(15000);
    await page.addInitScript(() => {
        window.__f3Pendientes = 0;
        window.__f3Errores = [];
        window.__f3Respuestas = [];
        const fetchReal = window.fetch.bind(window);
        window.fetch = async (...args) => {
            const respuesta = await fetchReal(...args);
            const ruta = new URL(typeof args[0] === 'string' ? args[0] : args[0].url, location.href).pathname;
            if (ruta.startsWith('/api/')) {
                const texto = await respuesta.clone().text();
                window.__f3Respuestas.push({
                    url: ruta, method: (args[1]?.method || 'GET').toUpperCase(), status: respuesta.status, texto
                });
            }
            return respuesta;
        };

        function vigilar(listener) {
            return function (evento) {
                const resultado = listener.call(this, evento);
                if (resultado && typeof resultado.then === 'function') {
                    window.__f3Pendientes++;
                    Promise.resolve(resultado).then(() => window.__f3Pendientes--, error => {
                        window.__f3Errores.push(String(error));
                        window.__f3Pendientes--;
                    });
                }
                return resultado;
            };
        }

        const agregar = EventTarget.prototype.addEventListener;
        EventTarget.prototype.addEventListener = function (tipo, listener, opciones) {
            return agregar.call(this, tipo, tipo === 'click' && typeof listener === 'function' ? vigilar(listener) : listener, opciones);
        };
        for (const propiedad of ['onclick', 'onsubmit', 'onchange']) {
            const descriptor = Object.getOwnPropertyDescriptor(HTMLElement.prototype, propiedad);
            if (descriptor) Object.defineProperty(HTMLElement.prototype, propiedad, {
                ...descriptor, set(listener) {
                    descriptor.set.call(this, typeof listener === 'function' ? vigilar(listener) : listener);
                }
            });
        }

    });
    page.on('pageerror', e => informe.page_errors.push(String(e)));
    page.on('response', r => {
        // El tablero consulta la analítica al entrar; sin ms-analitica el 503 es la degradación esperada.
        const analiticaApagada = r.status() === 503 && r.url().includes('/api/reportes-inteligentes?');
        if (r.url().includes('/api/') && r.status() >= 500 && !analiticaApagada) informe.api_errors.push({
            url: r.url().replace(base, ''), status: r.status()
        });
        if (r.url().includes('/js/')) informe.assets.push({
            url: r.url().replace(base, ''), status: r.status(), mime: r.headers()['content-type']
        });
    });
    page.on('dialog', d => d.accept());
    return page;
}

async function login(page, usuario = 'gerente') {
    await page.goto(base + '/login');
    await page.locator('#captchaDisplay img').waitFor();
    await page.locator('#username').fill(usuario);
    await page.locator('#password').fill('PruebaFase3abc9');
    await page.locator('#captchaInput').fill('F3TEST');
    await page.locator('#btnLogin').click();
    await page.waitForURL(base + '/');
    await page.waitForFunction(() => document.getElementById('viewTitle').textContent === 'Panel Principal');
}

async function comprobarEntradaNativa(page) {
    const entradas = await page.locator('script[src^="/js/"]').evaluateAll(xs => xs.map(x => ({
        type: x.type, src: x.getAttribute('src')
    })));
    assert.deepEqual(entradas, [{type: 'module', src: '/js/bootstrap.js?v=fase3'}]);
    const globales = await page.evaluate(() => ['api', 'sesion', 'renderInicio', 'renderObras', 'renderAuditoria', 'renderUsuarios'].map(nombre => typeof window[nombre]));
    assert.deepEqual(globales, ['undefined', 'undefined', 'undefined', 'undefined', 'undefined', 'undefined']);
}

async function listo(page) {
    await page.waitForFunction(() => window.__f3Pendientes === 0);
    // Esperar al trabajo de la aplicacion; networkidle depende de conexiones ajenas al renderer.
    assert.deepEqual(await page.evaluate(() => window.__f3Errores), []);
    await page.waitForFunction(() => !document.getElementById('moduleContainer').textContent.includes('Cargando...'));
    assert.doesNotMatch(await page.locator('#moduleContainer').innerText(), /ReferenceError|not defined|Cannot read|is not a function/);
}

async function navegar(page, label) {
    await page.locator('#sidebarNav button').filter({hasText: new RegExp('^' + label.replace(/[.*+?^${}()|[\]\\]/g, '\\$&') + '$')}).click();
    await listo(page);
}

async function comprobarCronograma(page, rol) {
    await page.locator('.gantt-table').waitFor();
    if (rol === 'CONTADOR') {
        assert.equal(await page.locator('[data-programar]').count(), 0);
        return;
    }
    await page.locator('[data-programar]').first().click();
    const inicio = await page.locator('#ganttInicio').getAttribute('min');
    const fin = await page.locator('#ganttFin').getAttribute('max');
    await page.locator('#ganttInicio').fill(inicio);
    await page.locator('#ganttFin').fill(fin);
    const guardada = page.waitForResponse(r => r.url().includes('/programacion') && r.request().method() === 'PUT');
    await page.locator('#ganttFormulario button[type="submit"]').click();
    assert.equal((await guardada).status(), 200);
    await listo(page);
    await page.waitForFunction(() => document.querySelector('#ganttResumen')?.textContent.includes('1 programada'));
    await page.locator('#ganttEscala').selectOption('semana');
    await page.locator('#ganttFiltro').selectOption('Sin programar');
    assert.match(await page.locator('#ganttGrafico').innerText(), /No hay partidas con este estado/);
    await page.locator('#ganttFiltro').selectOption('todas');
    await page.locator('#ganttHoy').click();
    if (rol === 'GERENTE') {
        await page.setViewportSize({width: 1440, height: 1000});
        await page.screenshot({path: 'target/ui-gantt-desktop.png', fullPage: true});
        await page.setViewportSize({width: 390, height: 844});
        await page.waitForFunction(() => document.getElementById('appSidebar').getBoundingClientRect().right <= 0);
        assert.ok(await page.locator('#ganttFiltro').evaluate(e => e.clientWidth >= 240), 'El filtro debe mostrar completas sus opciones en móvil');
        assert.equal(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth), true);
        await page.screenshot({path: 'target/ui-gantt-mobile.png', fullPage: true});
        await page.setViewportSize({width: 360, height: 800});
        await page.waitForFunction(() => document.getElementById('appSidebar').getBoundingClientRect().right <= 0);
        assert.ok(await page.locator('#ganttFiltro').evaluate(e => e.clientWidth >= 240), 'El filtro debe conservar espacio a 360px');
        assert.equal(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth), true);
        const css = ['sigoc.css', 'cronograma.css'].map(nombre => fs.readFileSync(path.join(__dirname, '../src/main/resources/static/css', nombre), 'utf8')).join('\n');
        const contenido = await page.evaluate(() => {
            const copia = document.documentElement.cloneNode(true);
            copia.querySelectorAll('script,link[rel="stylesheet"]').forEach(e => e.remove());
            return copia.outerHTML;
        });
        fs.writeFileSync('target/gantt-review.html', '<!doctype html>' + contenido.replace('</head>', '<style>' + css + '</style></head>'));
        await page.setViewportSize({width: 1280, height: 720});
    }
}

(async () => {
    try {
        const channel = process.env.SIGOC_BROWSER_CHANNEL || (process.platform === 'win32' ? 'msedge' : undefined);
        browser = await chromium.launch({headless: true, ...(channel ? {channel} : {})});
        informe.browser_version = browser.version();
        for (const rol of ['ADMIN', 'GERENTE', 'RESIDENTE', 'ALMACENERO', 'CONTADOR']) {
            await escenario('navegacion_' + rol + '_cache_fria_y_caliente', async () => {
                const context = await browser.newContext({acceptDownloads: true});
                const page = await nuevaPagina(context);
                try {
                    await login(page, rol.toLowerCase());
                    await listo(page);
                    if (rol === 'GERENTE') {
                        await page.setViewportSize({width: 1440, height: 900});
                        await page.screenshot({path: 'target/ui-gerente-desktop.png', fullPage: true});
                        await page.setViewportSize({width: 390, height: 844});
                        await page.screenshot({path: 'target/ui-gerente-mobile.png', fullPage: true});
                        await page.setViewportSize({width: 1280, height: 720});
                    }
                    const grupos = [['INICIO'], ['OBRAS', 'PARTIDAS', 'AVANCES', 'PRODUCCION'], ['MATERIALES', 'PROVEEDORES', 'COMPRAS', 'CONSUMOS', 'PERSONAL', 'ASISTENCIA'], ['FINANZAS', 'CLIENTES', 'VALORIZACIONES', 'PAGOS', 'REPORTES'], ['AUDITORIA', 'USUARIOS']].flat();
                    const esperados = grupos.map(id => baseline.find(m => m.id === id)).filter(m => m.roles.includes(rol)).map(m => m.label);
                    for (let vuelta = 0; vuelta < 2; vuelta++) {
                        if (vuelta) {
                            await page.reload();
                            await page.waitForFunction(() => document.getElementById('viewTitle').textContent === 'Panel Principal');
                        }
                        await comprobarEntradaNativa(page);
                        assert.deepEqual(await page.locator('#sidebarNav button').allTextContents(), esperados);
                        for (const label of esperados) {
                            console.log(rol + ': ' + label);
                            await navegar(page, label);
                            assert.equal(await page.locator('#viewTitle').innerText(), label);
                            if (!vuelta && await page.locator('#visorCronograma').count()) await comprobarCronograma(page, rol);
                        }
                    }
                } finally {
                    await context.close();
                }
            });
        }
        await escenario('navegacion_con_respuestas_fuera_de_orden', async () => {
            const context = await browser.newContext();
            const page = await nuevaPagina(context);
            let liberar;
            try {
                await login(page);
                await listo(page);
                let avisar;
                const iniciada = new Promise(resolve => {
                    avisar = resolve;
                });
                const retenida = new Promise(resolve => {
                    liberar = resolve;
                });
                await page.route('**/api/obras', async route => {
                    avisar();
                    await retenida;
                    await route.continue();
                });
                await page.getByRole('button', {name: 'Obras', exact: true}).click();
                await iniciada;
                await page.getByRole('button', {name: 'Materiales y Stock', exact: true}).click();
                await page.getByRole('heading', {name: 'Catálogo e Inventario de Materiales'}).waitFor();
                liberar();
                await listo(page);
                assert.equal(await page.locator('#viewTitle').innerText(), 'Materiales y Stock');
                assert.equal(await page.getByRole('heading', {name: 'Listado de Obras'}).count(), 0);
            } finally {
                if (liberar) liberar();
                await context.close();
            }
        });
        await require('./fase3-flujos.cjs')({browser, base, escenario, nuevaPagina, login, navegar, listo});
  await require('./fase4-flujos.cjs')({browser,base,escenario,nuevaPagina,login,navegar,listo});
        assert.deepEqual(informe.page_errors, []);
        assert.deepEqual(informe.api_errors, []);
        assert.ok(informe.assets.length > 0);
        const assetsJavaScript = new Set(informe.assets.filter(a => a.status === 200 && /javascript/.test(a.mime)).map(a => a.url));
        assert.ok(informe.assets.every(a => a.status === 304 ? assetsJavaScript.has(a.url) : a.status === 200 && /javascript/.test(a.mime)), JSON.stringify(informe.assets));
        informe.passed = true;
        informe.active_scenario = null;
    } catch (e) {
        console.error(e);
        informe.error = String(e);
        process.exitCode = 1;
    } finally {
        if (browser) {
            await browser.close();
            informe.browser_closed = true;
        }
        guardarInforme();
    }
})();
