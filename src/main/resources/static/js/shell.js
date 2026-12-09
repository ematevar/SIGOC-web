import {montarHtmlSeguro} from './core/dom-seguro.js?v=fase3';
import {crearRegistro} from './registro.js?v=fase3';
import {iniciarAvisosTelegram} from './capabilities/notificaciones/telegram.js?v=fase3';
import {crearVistasObras} from './capabilities/obras/vistas.js?v=fase3';
import {crearVistaClientes} from './capabilities/clientes/vista.js?v=fase3';
import {crearVistasAbastecimiento} from './capabilities/abastecimiento/vistas.js?v=fase3';
import {crearVistasPersonal} from './capabilities/personal/vistas.js?v=fase3';
import {crearVistaFinanzas} from './capabilities/finanzas/vista.js?v=fase3';
import {crearVistaReportes} from './capabilities/reportes/vista.js?v=fase3';
import {crearVistaValorizaciones} from './capabilities/cobranza/valorizaciones.js?v=fase3';
import {crearVistaPagos} from './capabilities/cobranza/pagos.js?v=fase3';
import {crearVistaAuditoria} from './capabilities/auditoria/vista.js?v=fase3';
import {montarTableroGerencial} from './capabilities/reportes/tablero.js?v=fase3';
export async function iniciarAplicacion(core){
const {sesion,api,sidebarNav,moduleContainer,viewTitle,stockAlertBanner,modalClave,btnCancelarClave,esc,mostrarAlerta,ocultarAlerta}=core;
let moduloActual='INICIO';
let revision=0;
const limpiezasVista=new Set();
let opcionesNavegacion={};
const alSalir=fn=>{limpiezasVista.add(fn);return ()=>limpiezasVista.delete(fn);};
const navegar=(id,opciones={})=>{opcionesNavegacion=opciones;return seleccionarModulo(id);};
const contexto={api,sesion,moduleContainer,esc,hoyIso:core.hoyIso,mostrarAlerta,cargarAlertasStock,alSalir,navegar};
const crearVistas=ctx=>({...crearVistasObras(ctx),...crearVistaClientes(ctx),...crearVistasAbastecimiento(ctx),...crearVistasPersonal(ctx),...crearVistaFinanzas(ctx),...crearVistaReportes(ctx),...crearVistaValorizaciones(ctx),...crearVistaPagos(ctx),...crearVistaAuditoria(ctx)});
const vistas=Object.fromEntries(Object.keys(crearVistas(contexto)).map(id=>[id,()=>{
 const actual=revision,esVistaActual=()=>actual===revision;
 const comprobar=()=>{if(!esVistaActual())throw new Error('Vista reemplazada.');};
 const apiVista=async(...args)=>{comprobar();const resultado=await api(...args);comprobar();return resultado;};
 const ctx={...contexto,idObraInicial:opcionesNavegacion.idObra,esVistaActual,api:apiVista,mostrarAlerta:(...args)=>{if(esVistaActual())mostrarAlerta(...args);},
  cargarAlertasStock:()=>cargarAlertasStock(actual)};
 return crearVistas(ctx)[id]();
}]));
const MODULOS=crearRegistro({INICIO:renderInicio,USUARIOS:renderUsuarios,...vistas});
// SIGOC Web - Enrutador principal, Dashboard y Usuarios

// Agrupación visual del menú por flujo operativo (los permisos siguen en MODULOS)
const GRUPOS_NAV = [
    { titulo: 'Inicio', ids: ['INICIO'] },
    { titulo: 'Ingeniería y campo', ids: ['OBRAS', 'PARTIDAS', 'AVANCES', 'PRODUCCION'] },
    { titulo: 'Almacén y personal', ids: ['MATERIALES', 'PROVEEDORES', 'COMPRAS', 'CONSUMOS', 'PERSONAL', 'ASISTENCIA'] },
    { titulo: 'Finanzas y control', ids: ['FINANZAS', 'CLIENTES', 'VALORIZACIONES', 'PAGOS', 'REPORTES'] },
    { titulo: 'Auditoría y seguridad', ids: ['AUDITORIA', 'USUARIOS'] }
];

const ACCESOS_PRINCIPALES = {
    ADMIN: ['USUARIOS'],
    GERENTE: ['OBRAS', 'REPORTES', 'AUDITORIA'],
    RESIDENTE: ['AVANCES', 'PRODUCCION', 'CONSUMOS'],
    ALMACENERO: ['MATERIALES', 'COMPRAS', 'CONSUMOS'],
    CONTADOR: ['FINANZAS', 'VALORIZACIONES', 'PAGOS']
};

// Máximo de obras consultadas para el resumen de avance del panel
const MAX_OBRAS_PANEL = 12;

function crearElemento(etiqueta, clase, texto) {
    const el = document.createElement(etiqueta);
    if (clase) el.className = clase;
    if (texto !== undefined) el.textContent = texto;
    return el;
}

function grupoDeModulo(id) {
    const grupo = GRUPOS_NAV.find(g => g.ids.includes(id));
    return grupo ? grupo.titulo : 'SIGOC Web';
}

function renderSidebar() {
    const { scrollTop, scrollLeft } = sidebarNav;
    montarHtmlSeguro(sidebarNav, '');
    const permitidos = MODULOS.filter(m => m.roles.includes(sesion.rol));
    const agrupados = GRUPOS_NAV.flatMap(g => g.ids);
    const grupos = [
        ...GRUPOS_NAV,
        { titulo: 'Otros', ids: permitidos.filter(m => !agrupados.includes(m.id)).map(m => m.id) }
    ];

    grupos.forEach(g => {
        const modulos = g.ids.map(id => permitidos.find(m => m.id === id)).filter(Boolean);
        if (modulos.length === 0) return;
        modulos.forEach((m, i) => {
            const btn = crearElemento('button', `nav-btn ${m.id === moduloActual ? 'active' : ''}`, m.label);
            btn.type = 'button';
            if (i === 0) btn.dataset.grupo = g.titulo; // el CSS dibuja el rótulo del grupo
            if (m.id === moduloActual) btn.setAttribute('aria-current', 'page');
            btn.addEventListener('click', () => seleccionarModulo(m.id));
            sidebarNav.appendChild(btn);
        });
    });

    sidebarNav.scrollTop = scrollTop;
    sidebarNav.scrollLeft = scrollLeft;
    sidebarNav.querySelector?.('.nav-btn.active')?.scrollIntoView({ block: 'nearest', inline: 'nearest' });
}

async function cargarAlertasStock(actual=revision) {
    if (!['GERENTE', 'ALMACENERO', 'RESIDENTE'].includes(sesion.rol) || sesion.requiereCambioClave) {
        stockAlertBanner.classList.add('hidden');
        return [];
    }
    try {
        const alertas = await api('/api/materiales/alertas');
        if(actual!==revision)return [];
        if (alertas && alertas.length > 0) {
            const lista = alertas.map(a => `${a.nombre} (${a.stockActual} / min ${a.stockMinimo} ${a.unidadMedida})`).join(' · ');
            stockAlertBanner.replaceChildren();
            const strong = document.createElement('strong');
            strong.textContent = 'Alerta de Stock Mínimo (RF-06): ';
            const span = document.createElement('span');
            span.textContent = lista;
            stockAlertBanner.append(strong, span);
            stockAlertBanner.classList.remove('hidden');
        } else {
            stockAlertBanner.classList.add('hidden');
        }
        return alertas || [];
    } catch {
        // null = no se pudo consultar; no debe confundirse con "sin alertas".
        if(actual===revision)stockAlertBanner.classList.add('hidden');
        return null;
    }
}

// Menú lateral como drawer en pantallas angostas (el CSS decide cuándo aplica)
const sidebar = document.getElementById('appSidebar');
const btnMenu = document.getElementById('btnMenu');
const fondoMenu = document.getElementById('sidebarBackdrop');

function alternarMenu(abierto) {
    sidebar?.classList?.toggle('is-open', abierto);
    btnMenu?.setAttribute?.('aria-expanded', String(abierto));
}

async function seleccionarModulo(id) {
    for(const limpiar of limpiezasVista)limpiar();
    limpiezasVista.clear();
    const actual=++revision;
    alternarMenu(false);
    moduloActual = id;
    ocultarAlerta();
    renderSidebar();
    const def = MODULOS.find(m => m.id === id);
    viewTitle.textContent = def ? def.label : 'SIGOC Web';
    document.getElementById('viewBreadcrumb').textContent = `${grupoDeModulo(id)} · ${sesion.rolEtiqueta}`;
    window.scrollTo?.(0, 0);
    montarHtmlSeguro(moduleContainer, '<div class="card estado-carga" role="status" aria-live="polite"><span class="spinner" aria-hidden="true"></span><span>Cargando...</span></div>');
    if (sesion.requiereCambioClave) {
        montarHtmlSeguro(moduleContainer, '<div class="card">Debes cambiar la contraseña inicial antes de continuar.</div>');
        return;
    }
    try {
        if(def && typeof def.render==='function')await def.render();
        else montarHtmlSeguro(moduleContainer, '<div class="card">Módulo no disponible.</div>');
    } catch (e) {
        if(actual!==revision)return;
        mostrarAlerta(e.message, 'error');
        moduleContainer.replaceChildren();
        // Estado de error con salida clara: nunca una pantalla en blanco.
        const errCard = document.createElement('div');
        errCard.className = 'card estado-vacio is-error';
        const titulo = document.createElement('strong');
        titulo.textContent = 'No se pudo cargar este módulo';
        const detalle = document.createElement('p');
        detalle.textContent = e.message || 'Error al cargar el módulo.';
        const reintentar = document.createElement('button');
        reintentar.type = 'button';
        reintentar.className = 'btn btn-secondary btn-sm';
        reintentar.textContent = 'Reintentar';
        reintentar.onclick = () => seleccionarModulo(id);
        errCard.append(titulo, detalle, reintentar);
        moduleContainer.appendChild(errCard);
    }
}

function formatoSoles(valor) {
    return `S/ ${Number(valor || 0).toLocaleString('es-PE', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`;
}

function crearKpi(etiqueta, valor, detalle, estado) {
    const card = crearElemento('div', `kpi-card ${estado || ''}`.trim());
    const val = crearElemento('div', 'kpi-value', String(valor));
    if (String(valor).length > 11) val.classList.add('is-text');
    card.append(crearElemento('div', 'kpi-label', etiqueta), val);
    if (detalle) card.appendChild(crearElemento('div', 'kpi-hint', detalle));
    return card;
}

function crearCard(titulo, ...contenido) {
    const card = crearElemento('div', 'card');
    card.append(crearElemento('h3', '', titulo), ...contenido);
    return card;
}

async function cargarAvanceObras(obras) {
    return Promise.all(obras.slice(0, MAX_OBRAS_PANEL).map(async obra => {
        try {
            const pond = await api(`/api/avances/obra/${obra.idObra}`);
            return { obra, avance: Number(pond.avanceAcumulado || 0) };
        } catch {
            return { obra, avance: null };
        }
    }));
}

function crearResumenAvance(resumen, totalActivas) {
    const contenedor = crearElemento('div');
    if (resumen.length === 0) {
        contenedor.appendChild(crearElemento('p', 'dash-empty', 'No hay obras activas registradas.'));
    }
    resumen.forEach(({ obra, avance }) => {
        const fila = crearElemento('div', 'obra-row');
        const cabecera = crearElemento('div', 'obra-head');
        cabecera.append(
            crearElemento('span', 'obra-name', obra.nombre),
            crearElemento('span', 'obra-pct', avance === null ? 'Sin dato' : `${avance.toFixed(2)}%`)
        );
        const pista = crearElemento('div', 'progress-track');
        const barra = crearElemento('div', 'progress-fill');
        barra.style.width = `${Math.min(100, Math.max(0, avance || 0))}%`;
        pista.appendChild(barra);
        const detalle = [obra.estado, obra.fechaFinPlan ? `Fin planificado: ${obra.fechaFinPlan}` : '']
            .filter(Boolean).join(' · ');
        fila.append(cabecera, pista, crearElemento('div', 'obra-meta', detalle));
        contenedor.appendChild(fila);
    });
    if (totalActivas > resumen.length) {
        contenedor.appendChild(crearElemento('p', 'dash-note',
            `Se muestran ${resumen.length} de ${totalActivas} obras activas.`));
    }
    return crearCard('Avance físico de obras activas', contenedor);
}

function crearListaStock(alertas) {
    const contenedor = crearElemento('div');
    if (!alertas) {
        contenedor.appendChild(crearElemento('p', 'dash-empty', 'No se pudo consultar el stock. Vuelve a cargar la página.'));
    } else if (alertas.length === 0) {
        contenedor.appendChild(crearElemento('p', 'dash-empty', 'Sin materiales en alerta de stock.'));
    }
    (alertas || []).forEach(a => {
        const fila = crearElemento('div', 'stock-row');
        fila.append(
            crearElemento('span', '', a.nombre),
            crearElemento('span', 'stock-qty', `${a.stockActual} / ${a.stockMinimo} ${a.unidadMedida || ''}`.trim())
        );
        contenedor.appendChild(fila);
    });
    return crearCard('Materiales críticos (actual / mínimo)', contenedor);
}

function crearUsuariosPorRol(usuarios) {
    const conteo = new Map();
    usuarios.forEach(u => conteo.set(u.rol, (conteo.get(u.rol) || 0) + 1));
    const contenedor = crearElemento('div');
    conteo.forEach((cantidad, rol) => {
        const fila = crearElemento('div', 'stock-row');
        fila.append(crearElemento('span', '', rol), crearElemento('span', 'obra-pct', String(cantidad)));
        contenedor.appendChild(fila);
    });
    return crearCard('Usuarios por rol', contenedor);
}

function crearAccesos(titulo, modulos) {
    const lista = crearElemento('div', 'shortcut-list');
    modulos.forEach(m => {
        const boton = crearElemento('button', 'shortcut');
        boton.type = 'button';
        const texto = crearElemento('span', '', m.label);
        texto.appendChild(crearElemento('small', '', grupoDeModulo(m.id)));
        boton.appendChild(texto);
        boton.onclick = () => { seleccionarModulo(m.id).catch(console.error); };
        lista.appendChild(boton);
    });
    return crearCard(titulo, lista);
}

async function renderInicio() {
    if(sesion.rol==='GERENTE') {
        const actual=revision;
        return montarTableroGerencial({api,contenedor:moduleContainer,esc,hoyIso:core.hoyIso,
            esVistaActual:()=>actual===revision,alSalir,navegar});
    }

    const actual=revision;
    const permitidos = MODULOS.filter(m => m.id !== 'INICIO' && m.roles.includes(sesion.rol));
    const puede = id => permitidos.some(m => m.id === id);
    const veStock = ['GERENTE', 'ALMACENERO', 'RESIDENTE'].includes(sesion.rol);

    const [obras, alertas, usuarios] = await Promise.all([
        puede('OBRAS') ? api('/api/obras').catch(() => null) : null,
        cargarAlertasStock(),
        puede('USUARIOS') ? api('/api/usuarios').catch(() => null) : null
    ]);
    const activas = (obras || []).filter(o => o.operable);
    const resumen = obras && puede('AVANCES') ? await cargarAvanceObras(activas) : null;

    // El usuario pudo cambiar de módulo mientras llegaban los datos
    if (actual!==revision) return;

    const kpis = crearElemento('div', 'kpi-grid');
    const paneles = [];

    if (usuarios) {
        const habilitados = usuarios.filter(u => u.activo).length;
        const inactivos = usuarios.length - habilitados;
        kpis.append(
            crearKpi('Usuarios registrados', usuarios.length),
            crearKpi('Usuarios activos', habilitados, '', 'is-ok'),
            crearKpi('Usuarios inactivos', inactivos, '', inactivos ? 'is-warn' : 'is-ok')
        );
        paneles.push(crearUsuariosPorRol(usuarios));
    }

    if (obras) {
        kpis.appendChild(crearKpi('Obras activas', activas.length, `${obras.length} registradas`));
        if (['GERENTE', 'CONTADOR'].includes(sesion.rol)) {
            const presupuesto = activas.reduce((s, o) => s + Number(o.presupuestoTotal || 0), 0);
            kpis.appendChild(crearKpi('Presupuesto en ejecución', formatoSoles(presupuesto), 'Suma de obras activas'));
        }
    }

    const conDato = (resumen || []).filter(r => r.avance !== null);
    if (conDato.length > 0) {
        const promedio = conDato.reduce((s, r) => s + r.avance, 0) / conDato.length;
        kpis.appendChild(crearKpi('Avance físico promedio', `${promedio.toFixed(2)}%`,
            `Promedio simple de ${conDato.length} obra(s)`));
    }
    if (resumen && (resumen.length === 0 || conDato.length > 0)) {
        paneles.push(crearResumenAvance(resumen, activas.length));
    }

    if (veStock && !sesion.requiereCambioClave) {
        kpis.appendChild(alertas
            ? crearKpi('Alertas de stock', alertas.length, 'Materiales bajo el mínimo', alertas.length ? 'is-warn' : 'is-ok')
            : crearKpi('Alertas de stock', '—', 'No se pudo consultar', 'is-warn'));
        paneles.push(crearListaStock(alertas));
    }

    moduleContainer.replaceChildren();
    if (kpis.childElementCount > 0) moduleContainer.appendChild(kpis);

    if (paneles.length > 0) {
        const rejilla = crearElemento('div', `dash-grid ${paneles.length === 1 ? 'is-single' : ''}`.trim());
        rejilla.append(...paneles);
        moduleContainer.appendChild(rejilla);
    }

    const principales = (ACCESOS_PRINCIPALES[sesion.rol] || [])
        .map(id => permitidos.find(m => m.id === id)).filter(Boolean);
    const otros = permitidos.filter(m => !principales.includes(m));
    if (principales.length > 0) moduleContainer.appendChild(crearAccesos('Accesos directos', principales));
    if (otros.length > 0) moduleContainer.appendChild(crearAccesos('Otros módulos', otros));
}

// Marca columnas de cifras (derecha, tabular) y de códigos o fechas (monoespaciado)
const RE_CIFRA = /^(?:(?:S\/|US\$|USD|PEN)\s*)?-?\d[\d.,]*(?:\s*%)?(?:\s*\(-?\d[\d.,]*\s*%?\))?(?:\s+[^\d\s]\S{0,11})?$/;
const RE_CODIGO = /^(?:\d{4}-\d{2}(?:-\d{2}.*)?|\d{1,2}:\d{2}(?::\d{2})?|#\d+|[A-Z]{1,4}\d{0,3}-\d+)$/;
const RE_COLUMNA_IDENTIFICADOR = /^(?:id\b|n°|ruc|dni|documento|tel[eé]fono|comprob\.|n[uú]mero|c[oó]d)/i;

function decorarTablas() {
    moduleContainer.querySelectorAll('table').forEach(tabla => {
        const encabezados = Array.from(tabla.querySelectorAll('thead th'));
        const filas = Array.from(tabla.querySelectorAll('tbody tr'))
            .filter(f => f.cells.length === encabezados.length);

        encabezados.forEach((th, i) => {
            const celdas = filas.map(f => f.cells[i]).filter(c => !c.querySelector('input, select, button'));
            const textos = celdas.map(c => c.textContent.trim()).filter(t => t && t !== '-');
            const sonCifras = textos.length > 0 && textos.every(t => RE_CIFRA.test(t));
            const sonCodigos = textos.length > 0 && textos.every(t => RE_CIFRA.test(t) || RE_CODIGO.test(t));
            const alinearDerecha = sonCifras && !RE_COLUMNA_IDENTIFICADOR.test(th.textContent.trim());

            th.classList.toggle('cell-num', alinearDerecha);
            celdas.forEach(c => {
                c.classList.toggle('cell-mono', sonCodigos);
                c.classList.toggle('cell-num', alinearDerecha);
            });
        });
    });
}


async function renderUsuarios() {
    const actual=revision;
    const [usuarios, roles] = await Promise.all([api('/api/usuarios'), api('/api/roles')]);
    if(actual!==revision)return;
    montarHtmlSeguro(moduleContainer, `
        <div class="card">
            <h3>Crear Usuario (RF-02)</h3>
            <form id="formUser" class="form-grid">
                <div class="form-group"><label>Nombre Completo *</label><input id="usNombre" required></div>
                <div class="form-group"><label>Usuario *</label><input id="usLogin" required></div>
                <div class="form-group"><label>Contraseña Inicial *</label><input id="usClave" type="password" minlength="8" required></div>
                <div class="form-group"><label>Rol *</label><select id="usRol">${roles.map(r => `<option value="${r.idRol}">${esc(r.nombreRol)}</option>`).join('')}</select></div>
                <div class="form-group"><button type="submit" class="btn btn-primary">Crear Usuario</button></div>
            </form>
        </div>
        <div class="card">
            <h3>Usuarios Registrados</h3>
            <div class="table-wrap"><table>
                <thead><tr><th>ID</th><th>Nombre</th><th>Usuario</th><th>Rol</th><th>Estado</th><th>Acción</th></tr></thead>
                <tbody>${usuarios.map(u => `<tr>
                    <td>${u.idUsuario}</td>
                    <td>${esc(u.nombreCompleto)}</td>
                    <td>${esc(u.usuario)}</td>
                    <td>${esc(u.rol)}</td>
                    <td><span class="badge ${u.activo ? 'badge-ok' : 'badge-danger'}">${u.activo ? 'Activo' : 'Inactivo'}</span></td>
                    <td><button class="btn btn-secondary btn-sm" data-toggle="${u.idUsuario}" data-act="${!u.activo}">${u.activo ? 'Desactivar' : 'Activar'}</button></td>
                </tr>`).join('')}</tbody>
            </table></div>
        </div>`);

    document.querySelectorAll('[data-toggle]').forEach(b => b.onclick = async () => {
        try {
            await api(`/api/usuarios/${b.dataset.toggle}/estado`, {
                method: 'PATCH',
                body: { activo: b.dataset.act === 'true' }
            });
            mostrarAlerta('Estado actualizado.');
            if(actual===revision)await renderUsuarios();
        } catch (err) { mostrarAlerta(err.message, 'error'); }
    });

    document.getElementById('formUser').onsubmit = async (e) => {
        e.preventDefault();
        try {
            await api('/api/usuarios', {
                method: 'POST',
                body: {
                    nombreCompleto: document.getElementById('usNombre').value.trim(),
                    usuario: document.getElementById('usLogin').value.trim(),
                    clave: document.getElementById('usClave').value,
                    idRol: Number(document.getElementById('usRol').value)
                }
            });
            mostrarAlerta('Usuario creado.');
            if(actual===revision)await renderUsuarios();
        } catch (err) { mostrarAlerta(err.message, 'error'); }
    };
}


function abrirModalClave(obligatorio) {
    document.getElementById('claveError').classList.add('hidden');
    document.getElementById('formClave').reset();
    document.getElementById('modalClaveTitulo').textContent = obligatorio
        ? 'Cambio de Contraseña Obligatorio (RF-01)' : 'Cambiar Contraseña';
    btnCancelarClave.classList.toggle('hidden', obligatorio);
    modalClave.classList.remove('hidden');
}

document.getElementById('btnAbrirClave').onclick = () => { alternarMenu(false); abrirModalClave(false); };
if (btnMenu) btnMenu.onclick = () => alternarMenu(!sidebar?.classList?.contains('is-open'));
if (fondoMenu) fondoMenu.onclick = () => alternarMenu(false);
document.addEventListener?.('keydown', e => {
    if (e.key !== 'Escape' || !sidebar?.classList?.contains('is-open')) return;
    alternarMenu(false);
    btnMenu?.focus?.();
});
globalThis.window?.matchMedia?.('(max-width: 900px)').addEventListener?.('change', () => alternarMenu(false));
btnCancelarClave.onclick = () => modalClave.classList.add('hidden');
iniciarAvisosTelegram({ api, documento: document, alAbrir: () => alternarMenu(false), puedeEnviarAlertas: sesion.rol === 'GERENTE' });

document.getElementById('formClave').onsubmit = async (e) => {
    e.preventDefault();
    const errDiv = document.getElementById('claveError');
    errDiv.classList.add('hidden');
    try {
        await api('/api/auth/cambiar-clave', {
            method: 'POST',
            body: {
                actual: document.getElementById('claveActual').value,
                nueva: document.getElementById('claveNueva').value
            }
        });
        sesion.requiereCambioClave = false;
        modalClave.classList.add('hidden');
        mostrarAlerta('Contraseña actualizada correctamente.');
        await cargarAlertasStock();
        await seleccionarModulo(moduloActual);
    } catch (err) {
        errDiv.textContent = err.message;
        errDiv.classList.remove('hidden');
    }
};

document.getElementById('btnLogout').onclick = async () => {
    try { await api('/api/auth/logout', { method: 'POST' }); } catch { /* ignore */ }
    window.location.href = '/login';
};

if (typeof MutationObserver === 'function') {
    new MutationObserver(decorarTablas).observe(moduleContainer, { childList: true, subtree: true });
}
renderSidebar();
if (sesion.requiereCambioClave) {
    abrirModalClave(true);
}
await seleccionarModulo('INICIO').catch(console.error);


return {modulos:MODULOS,seleccionarModulo};
}
