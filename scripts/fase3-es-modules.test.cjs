const {test} = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const root = path.resolve(__dirname, '..'), js = path.join(root, 'src/main/resources/static/js');

function recorrer(dir) {
    return fs.readdirSync(dir, {withFileTypes: true}).flatMap(e => e.isDirectory() ? recorrer(path.join(dir, e.name)) : [path.join(dir, e.name)]);
}

test('index carga una sola entrada ES versionada y conserva entradas independientes', () => {
    const html = fs.readFileSync(path.join(root, 'src/main/resources/templates/index.html'), 'utf8');
    const scripts = [...html.matchAll(/<script\b[^>]*>/g)].map(m => m[0]);
    assert.equal(scripts.length, 1);
    assert.match(scripts[0], /type="module"/);
    assert.match(scripts[0], /\/js\/bootstrap\.js\?v=fase3/);
    for (const archivo of ['login.js', 'pago-publico.js']) assert.ok(fs.existsSync(path.join(js, archivo)));
    for (const archivo of ['app.js', 'bootstrap-legacy.js', 'views/obras-view.js', 'views/almacen-personal-view.js', 'views/finanzas-pagos-view.js', 'views/auditoria-view.js']) assert.equal(fs.existsSync(path.join(js, archivo)), false, archivo);
});
test('el grafo ES resuelve archivos locales de una misma version sin puentes globales', () => {
    const files = recorrer(js).filter(f => f.endsWith('.js') && !['login.js', 'pago-publico.js'].includes(path.basename(f)));
    let enlaces = 0;
    for (const file of files) {
        const text = fs.readFileSync(file, 'utf8');
        assert.doesNotMatch(text, /window\.(?:api|sesion|MODULOS|renderObras|renderClientes)\s*=/);
        for (const m of text.matchAll(/(?:from\s+|import\s*\()['"]([^'"]+)['"]/g)) {
            assert.match(m[1], /\?v=fase3$/);
            assert.ok(fs.existsSync(path.resolve(path.dirname(file), m[1].split('?')[0])), file + ' -> ' + m[1]);
            enlaces++;
        }
    }
    assert.ok(enlaces >= 15);
});
test('cada renderizador de navegacion tiene una sola implementacion activa', () => {
    const names = ['renderInicio', 'renderObras', 'renderPartidas', 'renderAvances', 'renderMateriales', 'renderProveedores', 'renderCompras', 'renderConsumos', 'renderPersonal', 'renderAsistencia', 'renderProduccion', 'renderFinanzas', 'renderClientes', 'renderValorizaciones', 'renderPagos', 'renderReportes', 'renderAuditoria', 'renderUsuarios'];
    const files = recorrer(js).filter(f => f.endsWith('.js'));
    const source = files.map(f => fs.readFileSync(f, 'utf8')).join('\n');
    for (const name of names) assert.equal([...source.matchAll(new RegExp('\\bfunction\\s+' + name + '\\s*\\(', 'g'))].length, 1, name);
});
