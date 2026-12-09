import {montarHtmlSeguro} from '../../core/dom-seguro.js?v=fase3';
import {prepararArchivo,aplicarPropuesta} from './factura-ia.js?v=fase3';
import {num,cantidad,soles,fecha,filasOVacio,recortado} from '../../core/formato.js?v=fase3';
/** Vista de la capacidad con dependencias explicitas y revision de navegacion. */
export function crearVistasAbastecimiento({api,sesion,moduleContainer,esVistaActual=()=>true,esc,hoyIso,mostrarAlerta,cargarAlertasStock}){
/** Filtro de obra para historiales: con una obra elegida, la columna no repite su nombre. */
const selectorObra = (id, obras) => `<div class="filtro-tabla"><label for="${id}">Obra</label>
    <select id="${id}">${obras.length > 1 ? '<option value="">Todas las obras</option>' : ''}${obras.map(o => `<option value="${o.idObra}">${esc(o.nombre)}</option>`).join('')}</select></div>`;
async function renderMateriales() {
    const materiales = await api('/api/materiales');
    const esAdmin = sesion.rol === 'ALMACENERO';
    await cargarAlertasStock();

    if(!esVistaActual())return;
    montarHtmlSeguro(moduleContainer, `
        ${esAdmin ? `
        <div class="card">
            <h3 id="matTitulo">Nuevo Material</h3>
            <form id="formMat" class="form-grid">
                <div class="form-group"><label>Nombre *</label><input id="matNombre" required></div>
                <div class="form-group"><label>Unidad Medida *</label><input id="matUnidad" list="matUnidadList" required placeholder="bls, kg, m3"><datalist id="matUnidadList"><option value="bls"><option value="kg"><option value="m3"><option value="m2"><option value="und"><option value="varilla"><option value="galón"></datalist></div>
                <div class="form-group"><label>Stock Mínimo</label><input id="matMin" type="number" step="0.01" min="0" value="0"></div>
                <div class="form-group"><label>Costo Ref. (S/)</label><input id="matCosto" type="number" step="0.01" min="0" value="0"></div>
                <div class="form-group"><button type="submit" class="btn btn-primary">Guardar Material</button>
                    <button type="button" id="matCancelar" class="btn btn-secondary hidden">Cancelar edición</button></div>
            </form>
        </div>` : ''}
        <div class="card">
            <h3>Catálogo e Inventario de Materiales</h3>
            <div class="table-wrap"><table>
                <thead><tr><th>ID</th><th>Nombre</th><th>Unidad</th><th>Stock Actual</th><th>Stock Mínimo</th><th>Estado Stock</th>${esAdmin ? '<th>Acciones</th>' : ''}</tr></thead>
                <tbody id="tbMats"></tbody>
            </table></div>
        </div>`);

    montarHtmlSeguro(document.getElementById('tbMats'), filasOVacio(materiales, m => `
        <tr>
            <td>${m.idMaterial}</td>
            <td>${esc(m.nombre)}</td>
            <td>${esc(m.unidadMedida)}</td>
            <td><strong>${cantidad(m.stockActual)}</strong></td>
            <td>${cantidad(m.stockMinimo)}</td>
            <td><span class="badge ${m.alertaStock ? 'badge-warn' : 'badge-ok'}">${m.alertaStock ? 'Stock bajo' : 'Normal'}</span></td>
            ${esAdmin ? `<td><button class="btn btn-secondary btn-sm" data-editm="${m.idMaterial}">Editar</button>
                <button class="btn btn-danger btn-sm" data-delm="${m.idMaterial}">Eliminar</button></td>` : ''}
        </tr>`, esAdmin ? 7 : 6, 'Aún no hay materiales registrados.'));

    if (esAdmin) {
        let editId = null;
        const titulo = document.getElementById('matTitulo');
        const cancelar = document.getElementById('matCancelar');
        const salirEdicion = () => {
            editId = null;
            document.getElementById('formMat').reset();
            titulo.textContent = 'Nuevo Material';
            cancelar.classList.add('hidden');
        };
        cancelar.onclick = salirEdicion;
        const porId = new Map(materiales.map(m => [m.idMaterial, m]));
        document.querySelectorAll('[data-editm]').forEach(b => b.onclick = () => {
            const m = porId.get(Number(b.dataset.editm));
            if (!m) return;
            editId = m.idMaterial;
            document.getElementById('matNombre').value = m.nombre || '';
            document.getElementById('matUnidad').value = m.unidadMedida || '';
            document.getElementById('matMin').value = m.stockMinimo ?? 0;
            document.getElementById('matCosto').value = m.costoUnitarioRef ?? 0;
            titulo.textContent = `Editar Material: ${m.nombre}`;
            cancelar.classList.remove('hidden');
            document.getElementById('formMat').scrollIntoView({block: 'center', behavior: 'smooth'});
            document.getElementById('matNombre').focus({preventScroll: true});
        });
        document.querySelectorAll('[data-delm]').forEach(b => b.onclick = async () => {
            if (!confirm('¿Eliminar material?')) return;
            try {
                await api(`/api/materiales/${b.dataset.delm}`, { method: 'DELETE' });
                mostrarAlerta('Material eliminado.');
                await renderMateriales();
            } catch (err) { mostrarAlerta(err.message, 'error'); }
        });
        document.getElementById('formMat').onsubmit = async (e) => {
            e.preventDefault();
            try {
                await api(editId ? `/api/materiales/${editId}` : '/api/materiales', {
                    method: editId ? 'PUT' : 'POST',
                    body: {
                        nombre: document.getElementById('matNombre').value.trim(),
                        unidadMedida: document.getElementById('matUnidad').value.trim(),
                        stockMinimo: Number(document.getElementById('matMin').value),
                        costoUnitarioRef: Number(document.getElementById('matCosto').value)
                    }
                });
                mostrarAlerta(editId ? 'Material actualizado.' : 'Material guardado.');
                await renderMateriales();
            } catch (err) { mostrarAlerta(err.message, 'error'); }
        };
    }
}
async function renderProveedores() {
    const proveedores = await api('/api/proveedores');
    const puedeEscribir = ['GERENTE', 'ALMACENERO'].includes(sesion.rol);
    if(!esVistaActual())return;
    montarHtmlSeguro(moduleContainer, `
        ${puedeEscribir ? `
        <div class="card">
            <h3 id="prTitulo">Registrar Proveedor</h3>
            <form id="formProv" class="form-grid">
                <div class="form-group"><label>Razón Social *</label><input id="prRazon" maxlength="150" required></div>
                <div class="form-group"><label>RUC (11 dígitos) *</label><input id="prRuc" maxlength="11" inputmode="numeric" autocomplete="off" required placeholder="20123456789"></div>
                <div class="form-group"><label>Teléfono (7–9 dígitos)</label><input id="prTel" maxlength="9" inputmode="numeric" placeholder="952123456"></div>
                <div class="form-group"><label>Dirección</label><input id="prDir" maxlength="200"></div>
                <div class="form-group"><button type="submit" class="btn btn-primary">Guardar</button>
                    <button type="button" id="prCancelar" class="btn btn-secondary hidden">Cancelar edición</button></div>
            </form>
        </div>` : '<div class="alert alert-info">Vista de consulta (solo Gerente o Almacenero gestionan proveedores).</div>'}
        <div class="card">
            <h3>Proveedores Activos</h3>
            <div class="table-wrap"><table>
                <thead><tr><th>ID</th><th>Razón Social</th><th>RUC</th><th>Teléfono</th><th>Dirección</th>${puedeEscribir ? '<th>Acción</th>' : ''}</tr></thead>
                <tbody>
                    ${filasOVacio(proveedores, p => `<tr><td>${p.idProveedor}</td><td>${esc(p.razonSocial)}</td><td>${esc(p.ruc)}</td><td>${esc(p.telefono)}</td><td>${esc(p.direccion)}</td>${puedeEscribir ? `<td><button class="btn btn-secondary btn-sm" data-editpr="${p.idProveedor}">Editar</button>
                        <button class="btn btn-danger btn-sm" data-delpr="${p.idProveedor}">Eliminar</button></td>` : ''}</tr>`, puedeEscribir ? 6 : 5, 'Aún no hay proveedores registrados.')}
                </tbody>
            </table></div>
        </div>`);

    if (!puedeEscribir) return;
    let editId = null;
    const titulo = document.getElementById('prTitulo');
    const cancelar = document.getElementById('prCancelar');
    cancelar.onclick = () => {
        editId = null;
        document.getElementById('formProv').reset();
        titulo.textContent = 'Registrar Proveedor';
        cancelar.classList.add('hidden');
    };
    const porId = new Map(proveedores.map(p => [p.idProveedor, p]));
    document.querySelectorAll('[data-editpr]').forEach(b => b.onclick = () => {
        const p = porId.get(Number(b.dataset.editpr));
        if (!p) return;
        editId = p.idProveedor;
        document.getElementById('prRazon').value = p.razonSocial || '';
        document.getElementById('prRuc').value = p.ruc || '';
        document.getElementById('prTel').value = p.telefono || '';
        document.getElementById('prDir').value = p.direccion || '';
        titulo.textContent = `Editar Proveedor: ${p.razonSocial}`;
        cancelar.classList.remove('hidden');
        document.getElementById('formProv').scrollIntoView({block: 'center', behavior: 'smooth'});
        document.getElementById('prRazon').focus({preventScroll: true});
    });
    document.querySelectorAll('[data-delpr]').forEach(b => b.onclick = async () => {
        if (!confirm('¿Eliminar proveedor?')) return;
        try {
            await api(`/api/proveedores/${b.dataset.delpr}`, { method: 'DELETE' });
            mostrarAlerta('Proveedor eliminado.');
            await renderProveedores();
        } catch (err) { mostrarAlerta(err.message, 'error'); }
    });
    document.getElementById('formProv').onsubmit = async (e) => {
        e.preventDefault();
        try {
            await api(editId ? `/api/proveedores/${editId}` : '/api/proveedores', {
                method: editId ? 'PUT' : 'POST',
                body: {
                    razonSocial: document.getElementById('prRazon').value.trim(),
                    ruc: document.getElementById('prRuc').value.trim(),
                    telefono: document.getElementById('prTel').value.trim(),
                    direccion: document.getElementById('prDir').value.trim()
                }
            });
            mostrarAlerta(editId ? 'Proveedor actualizado.' : 'Proveedor guardado.');
            await renderProveedores();
        } catch (err) { mostrarAlerta(err.message, 'error'); }
    };
}
async function renderCompras() {
    const [compras, obras, materiales, proveedores] = await Promise.all([
        api('/api/compras'), api('/api/obras'), api('/api/materiales'), api('/api/proveedores')
    ]);
    const puedeEscribir = sesion.rol === 'ALMACENERO';
    const provMap = new Map(proveedores.map(p => [p.idProveedor, p]));
    const matOpciones = materiales.map(m => `<option value="${m.idMaterial}">${esc(m.nombre)} (${esc(m.unidadMedida)})</option>`).join('');

    if(!esVistaActual())return;
    montarHtmlSeguro(moduleContainer, `
        ${puedeEscribir ? `
        <div class="card">
            <h3>Registrar Compra de Material (RF-07)</h3>
            <section class="ia-panel" aria-labelledby="iaTitulo">
                <div class="ia-panel-cab">
                    <span class="badge badge-info">Asistente IA</span>
                    <strong id="iaTitulo">Completar con la foto de la factura</strong>
                </div>
                <div class="form-grid">
                    <div class="form-group"><label for="coArchivoIa">Foto o PDF de la factura (JPG, PNG, WEBP o PDF · máx. 2 MB)</label><input id="coArchivoIa" type="file" accept="image/jpeg,image/png,image/webp,application/pdf"></div>
                    <div class="form-group"><button type="button" id="btnLeerFactura" class="btn btn-secondary">Leer y proponer</button></div>
                </div>
                <p id="coIaEstado" class="ia-estado hidden" role="status" aria-live="polite"></p>
                <small class="ia-nota">El archivo se envía a Google (Gemini) solo para leerlo. La IA propone; tú revisas y registras.</small>
            </section>
            <div id="coAvisosIa" class="alert alert-warning hidden" style="margin:10px 0;"></div>
            <form id="formCompra">
                <div class="form-grid">
                    <div class="form-group"><label>Proveedor</label><select id="coProv">${proveedores.map(p => `<option value="${p.idProveedor}">${esc(p.razonSocial)}</option>`).join('')}</select></div>
                    <div class="form-group"><label>Obra Destino</label><select id="coObra">${obras.filter(o => o.operable).map(o => `<option value="${o.idObra}">${esc(o.nombre)}</option>`).join('')}</select></div>
                    <div class="form-group"><label>Comprobante</label><select id="coTipo"><option>Factura</option><option>Boleta</option></select></div>
                    <div class="form-group"><label>Nro. Comprobante *</label><input id="coNum" required placeholder="F001-000123"></div>
                    <div class="form-group"><label>Fecha Compra *</label><input id="coFecha" type="date" value="${hoyIso()}" required></div>
                </div>
                <div style="margin-top:12px;">
                    <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:8px;">
                        <strong>Detalle de Materiales</strong>
                        <button type="button" id="btnAddItemCompra" class="btn btn-secondary btn-sm">+ Agregar Material</button>
                    </div>
                    <div class="table-wrap"><table>
                        <thead><tr><th>Material</th><th>Cantidad *</th><th>Precio Unit. (S/) *</th><th>Subtotal (S/)</th><th></th></tr></thead>
                        <tbody id="tbCompraItems"></tbody>
                    </table></div>
                    <div style="display:flex;justify-content:space-between;align-items:center;margin-top:10px;">
                        <strong id="coTotalTxt">Total Compra: S/ 0.00</strong>
                        <button type="submit" class="btn btn-primary">Registrar Compra</button>
                    </div>
                </div>
            </form>
        </div>` : '<div class="alert alert-info">Vista de consulta (solo Almacenero o Administrador registran compras).</div>'}
        <div class="card">
            <h3>Historial de Compras</h3>
            <div class="table-wrap"><table>
                <thead><tr><th>ID</th><th>Fecha</th><th>Tipo</th><th>Número</th><th>Proveedor</th><th>Total (S/)</th></tr></thead>
                <tbody>${filasOVacio(compras, c => {
                    const prov = provMap.get(c.idProveedor);
                    return `<tr><td>${c.idCompra}</td><td>${fecha(c.fechaCompra)}</td><td>${esc(c.tipoComprobante)}</td><td>${esc(c.numeroComprobante)}</td><td>${prov ? recortado(prov.razonSocial, esc) : `#${c.idProveedor}`}</td><td>${soles(c.total)}</td></tr>`;
                }, 6, 'Aún no hay compras registradas.')}</tbody>
            </table></div>
        </div>`);

    if (!puedeEscribir) return;

    const matMap = new Map(materiales.map(m => [m.idMaterial, m]));
    const tbItems = document.getElementById('tbCompraItems');
    function recalcularTotalCompra() {
        let total = 0;
        tbItems.querySelectorAll('tr').forEach(tr => {
            const cant = Number(tr.querySelector('.ci-cant').value || 0);
            const precio = Number(tr.querySelector('.ci-precio').value || 0);
            const sub = cant * precio;
            tr.querySelector('.ci-sub').textContent = `S/ ${sub.toFixed(2)}`;
            total += sub;
        });
        document.getElementById('coTotalTxt').textContent = `Total Compra: S/ ${total.toFixed(2)}`;
    }
    function agregarFilaCompra(leido) {
        const tr = document.createElement('tr');
        montarHtmlSeguro(tr, `
            <td><select class="ci-mat">${matOpciones}</select><small class="ci-ref" style="display:block;color:var(--muted,#64748b);margin-top:4px;"></small></td>
            <td><input class="ci-cant" type="number" step="0.01" min="0.01" value="1" required></td>
            <td><input class="ci-precio" type="number" step="0.01" min="0.01" value="1" required></td>
            <td class="ci-sub">S/ 1.00</td>
            <td><button type="button" class="btn btn-danger btn-sm ci-del">Quitar</button></td>`);
        const actualizarRefMat = () => {
            const m = matMap.get(Number(tr.querySelector('.ci-mat').value));
            const refEl = tr.querySelector('.ci-ref');
            if (refEl) {
                refEl.textContent = m
                    ? `Ref: S/ ${Number(m.costoUnitarioRef || 0).toFixed(2)} / ${m.unidadMedida || 'und'}`
                    : '';
            }
        };
        tr.querySelector('.ci-mat').onchange = actualizarRefMat;
        actualizarRefMat();
        tr.querySelector('.ci-cant').oninput = recalcularTotalCompra;
        tr.querySelector('.ci-precio').oninput = recalcularTotalCompra;
        if (leido) aplicarPropuesta.fila(tr, leido, document);
        tr.querySelector('.ci-del').onclick = () => {
            if (tbItems.querySelectorAll('tr').length > 1) {
                tr.remove();
                recalcularTotalCompra();
            }
        };
        tbItems.appendChild(tr);
        recalcularTotalCompra();
    }
    agregarFilaCompra();
    document.getElementById('btnAddItemCompra').onclick = () => agregarFilaCompra();
    const btnLeer = document.getElementById('btnLeerFactura');
    btnLeer.onclick = async () => {
        const archivo = document.getElementById('coArchivoIa').files[0];
        if (!archivo) return mostrarAlerta('Elige la foto o el PDF de la factura.', 'error');
        const estadoIa = document.getElementById('coIaEstado');
        const decirIa = (texto, tipo) => {
            estadoIa.textContent = texto;
            estadoIa.className = `ia-estado ${tipo}`;
        };
        btnLeer.disabled = true;
        btnLeer.classList.add('is-loading');
        btnLeer.textContent = 'Leyendo…';
        decirIa('La IA está leyendo el comprobante. Puede tardar unos segundos…', 'is-cargando');
        try {
            const cuerpo = new FormData();
            cuerpo.append('archivo', await prepararArchivo(archivo));
            const propuesta = await api('/api/ia/facturas/lecturas', { method: 'POST', body: cuerpo });
            if (!esVistaActual()) return;
            aplicarPropuesta.formulario(propuesta, document, tbItems, agregarFilaCompra);
            recalcularTotalCompra();
            const discrepancia = propuesta.verificacionQr === 'NO_COINCIDE';
            decirIa(discrepancia ? 'Propuesta cargada con diferencias frente al QR de SUNAT: revisa los avisos en rojo.'
                : 'Propuesta cargada. Revisa cada dato antes de registrar la compra.', discrepancia ? 'is-error' : 'is-ok');
            mostrarAlerta('Propuesta cargada. Revísala antes de registrar la compra.', discrepancia ? 'warning' : 'success');
        } catch (err) {
            if (esVistaActual()) decirIa(`${err.message} Puedes registrar la compra manualmente.`, 'is-error');
            mostrarAlerta(err.message, 'error');
        }
        finally { btnLeer.disabled = false; btnLeer.classList.remove('is-loading'); btnLeer.textContent = 'Leer y proponer'; }
    };

    document.getElementById('formCompra').onsubmit = async (e) => {
        e.preventDefault();
        try {
            const items = Array.from(tbItems.querySelectorAll('tr')).map(tr => ({
                idMaterial: Number(tr.querySelector('.ci-mat').value),
                cantidad: Number(tr.querySelector('.ci-cant').value),
                precioUnitario: Number(tr.querySelector('.ci-precio').value)
            }));
            await api('/api/compras', {
                method: 'POST',
                body: {
                    idProveedor: Number(document.getElementById('coProv').value),
                    idObra: Number(document.getElementById('coObra').value),
                    tipoComprobante: document.getElementById('coTipo').value,
                    numeroComprobante: document.getElementById('coNum').value.trim(),
                    fechaCompra: document.getElementById('coFecha').value,
                    items
                }
            });
            mostrarAlerta('Compra registrada. Stock y egreso de material actualizados.');
            await cargarAlertasStock();
            await renderCompras();
        } catch (err) { mostrarAlerta(err.message, 'error'); }
    };
}
async function renderConsumos() {
    const [obras, materiales, consumos] = await Promise.all([
        api('/api/obras'), api('/api/materiales'), api('/api/consumos')
    ]);
    const esResidente = sesion.rol === 'RESIDENTE';
    const partidasAll = [];
    for (const o of obras) {
        const ps = await api(`/api/partidas?idObra=${o.idObra}`);
        ps.forEach(p => partidasAll.push({ ...p, obraNombre: o.nombre }));
    }

    const partMap = new Map(partidasAll.map(p => [p.idPartida, p]));
    const matMap = new Map(materiales.map(m => [m.idMaterial, m]));

    if(!esVistaActual())return;
    montarHtmlSeguro(moduleContainer, `
        ${esResidente ? `
        <div class="card">
            <h3>Registrar Consumo de Material en Partida (RF-08)</h3>
            <form id="formConsumo" class="form-grid">
                <div class="form-group"><label>Partida (Obra)</label><select id="csPartida">${partidasAll.map(p => `<option value="${p.idPartida}">${esc(p.obraNombre)} — ${esc(p.nombre)}</option>`).join('')}</select></div>
                <div class="form-group"><label>Material</label><select id="csMat">${materiales.map(m => `<option value="${m.idMaterial}">${esc(m.nombre)} (Disp: ${cantidad(m.stockActual)})</option>`).join('')}</select></div>
                <div class="form-group"><label>Fecha</label><input id="csFecha" type="date" value="${hoyIso()}" required></div>
                <div class="form-group"><label>Cantidad *</label><input id="csCant" type="number" step="0.01" min="0.01" required></div>
                <div class="form-group"><button type="submit" class="btn btn-primary">Registrar Consumo</button></div>
            </form>
            <div id="csStockInfo" class="alert alert-info" style="margin-top:10px;padding:8px 12px;"></div>
        </div>` : '<div class="alert alert-info">Vista de solo lectura: solo el Residente de Obra registra consumos de material (RF-08).</div>'}
        <div class="card">
            <h3>Consumos Registrados</h3>
            ${selectorObra('csFiltroObra', obras)}
            <div class="table-wrap"><table>
                <thead><tr><th>ID</th><th>Partida</th><th>Material</th><th>Fecha</th><th>Cantidad</th></tr></thead>
                <tbody id="tbConsumos"></tbody>
            </table></div>
        </div>`);

    const pintarConsumos = () => {
        const idObra = Number(document.getElementById('csFiltroObra').value);
        const lista = consumos.filter(c => !idObra || partMap.get(c.idPartida)?.idObra === idObra);
        montarHtmlSeguro(document.getElementById('tbConsumos'), filasOVacio(lista, c => {
            const par = partMap.get(c.idPartida);
            const mat = matMap.get(c.idMaterial);
            const partidaTxt = par ? (idObra ? par.nombre : `${par.obraNombre} — ${par.nombre}`) : `#${c.idPartida}`;
            const materialTxt = mat ? mat.nombre : `#${c.idMaterial}`;
            const cantTxt = `${num(c.cantidad)}${mat?.unidadMedida ? ` ${esc(mat.unidadMedida)}` : ''}`;
            return `<tr><td>${c.idConsumo}</td><td>${esc(partidaTxt)}</td><td>${esc(materialTxt)}</td><td>${fecha(c.fechaConsumo)}</td><td>${cantTxt}</td></tr>`;
        }, 5, idObra ? 'Esta obra aún no tiene consumos registrados.' : 'Aún no hay consumos registrados.'));
    };
    document.getElementById('csFiltroObra').onchange = pintarConsumos;
    pintarConsumos();

    if(sesion.rol==='GERENTE') {
        const bloque=document.createElement('section');bloque.className='card';
        montarHtmlSeguro(bloque,`<h3>Autorizar sobreconsumo</h3><p>El límite es acumulado por partida y material. La autorización tiene vigencia y queda auditada; no registra una salida.</p>
            <form id="formAutorizacionConsumo" class="form-grid"><div class="form-group"><label for="auPartida">Partida</label><select id="auPartida">${partidasAll.map(p=>`<option value="${p.idPartida}">${esc(p.obraNombre)} · ${esc(p.nombre)}</option>`).join('')}</select></div>
            <div class="form-group"><label for="auMaterial">Material</label><select id="auMaterial">${materiales.map(m=>`<option value="${m.idMaterial}">${esc(m.nombre)}</option>`).join('')}</select></div>
            <div class="form-group"><label for="auLimite">Cantidad acumulada máxima autorizada</label><input id="auLimite" type="number" min="0.01" step="0.01" required></div>
            <div class="form-group"><label for="auVence">Vigente hasta</label><input id="auVence" type="date" min="${hoyIso()}" value="${hoyIso()}" required></div>
            <div class="form-group"><label for="auMotivo">Motivo</label><input id="auMotivo" maxlength="300" required></div><button class="btn btn-primary" type="submit">Autorizar límite</button></form>`);
        moduleContainer.append(bloque);
        bloque.querySelector('form').onsubmit=async e=>{
            e.preventDefault();try {
                const res=await api('/api/consumos/autorizaciones',{method:'POST',body:{idPartida:Number(document.getElementById('auPartida').value),idMaterial:Number(document.getElementById('auMaterial').value),limite:Number(document.getElementById('auLimite').value),validoHasta:document.getElementById('auVence').value,motivo:document.getElementById('auMotivo').value.trim()}});
                mostrarAlerta(`Autorización #${res.idAutorizacion} registrada y auditada.`);
            }catch(error){mostrarAlerta(error.message,'error');}
        };
    }
    if (!esResidente) return;
    const csMatEl = document.getElementById('csMat');
    const csCantEl = document.getElementById('csCant');
    const csCantLbl = csCantEl?.closest('.form-group')?.querySelector('label');
    const csStockInfo = document.getElementById('csStockInfo');
    const actualizarUnidadConsumo = () => {
        const mat = matMap.get(Number(csMatEl.value));
        if (csCantLbl) {
            csCantLbl.textContent = mat?.unidadMedida ? `Cantidad (${mat.unidadMedida}) *` : 'Cantidad *';
        }
        if (!csStockInfo || !mat) return;
        const unidad = mat.unidadMedida || '';
        const stockActual = Number(mat.stockActual || 0);
        const stockMin = Number(mat.stockMinimo || 0);
        const cant = Number(csCantEl?.value || 0);
        const restante = stockActual - cant;
        let txt = `Stock disponible: ${cantidad(stockActual)} ${unidad} · Mínimo: ${cantidad(stockMin)} ${unidad}`.trim();
        let cls = 'alert alert-info';
        if (cant > 0) {
            if (restante < 0) {
                txt += ` · ⚠ Excede el stock disponible (faltan ${num(Math.abs(restante))} ${unidad})`.trimEnd();
                cls = 'alert alert-error';
            } else if (restante <= stockMin) {
                txt += ` · ⚠ Dejará el stock bajo mínimo (${num(restante)} ${unidad})`.trimEnd();
                cls = 'alert alert-warning';
            }
        }
        csStockInfo.textContent = txt;
        csStockInfo.className = cls;
    };
    const desvioInfo=document.createElement('p');desvioInfo.id='csDesvioInfo';desvioInfo.setAttribute('role','status');
    document.getElementById('formConsumo').after(desvioInfo);
    let revisionDesvio=0,temporizador;
    const actualizarDesvio=()=>{
        clearTimeout(temporizador);const revision=++revisionDesvio;
        temporizador=setTimeout(async()=>{
            if(!esVistaActual()||!desvioInfo.isConnected)return;
            const cantidad=Number(csCantEl.value||0);
            if(!Number.isFinite(cantidad)||cantidad<0)return;
            const p=new URLSearchParams({idPartida:document.getElementById('csPartida').value,idMaterial:csMatEl.value,cantidad:String(cantidad)});
            try {
                const r=await api(`/api/consumos/desvio?${p}`);
                if(!esVistaActual()||revision!==revisionDesvio)return;
                desvioInfo.textContent=r.presupuesto==null?'Sin presupuesto: asigna el material a la partida antes de registrar salidas.':`Consumo proyectado: ${r.porcentajeConsumido}% · Avance físico: ${r.avanceFisico}% · Desvío: ${r.desvio} puntos porcentuales. ${r.excede?'Excede el límite; requiere autorización del Gerente.':''}`;
            }catch(error){if(esVistaActual()&&revision===revisionDesvio)desvioInfo.textContent=error.message;}
        },250);
    };
    document.getElementById('csPartida').addEventListener('change',actualizarDesvio);
    csMatEl.addEventListener('change',actualizarDesvio);csCantEl.addEventListener('input',actualizarDesvio);
    actualizarDesvio();
    csMatEl.onchange = actualizarUnidadConsumo;
    if (csCantEl) csCantEl.oninput = actualizarUnidadConsumo;
    actualizarUnidadConsumo();

    document.getElementById('formConsumo').onsubmit = async (e) => {
        e.preventDefault();
        try {
            const res = await api('/api/consumos', {
                method: 'POST',
                body: {
                    idPartida: Number(document.getElementById('csPartida').value),
                    idMaterial: Number(document.getElementById('csMat').value),
                    fechaConsumo: document.getElementById('csFecha').value,
                    cantidad: Number(document.getElementById('csCant').value)
                }
            });
            mostrarAlerta(
                `Consumo registrado. Stock resultante: ${res.stockResultante}${res.alertaStockMinimo ? ' (ALERTA: bajo mínimo!)' : ''}${res.desvioPorcentual==null?'':` · Desvío de material: ${res.desvioPorcentual} puntos porcentuales${res.alertaSobreconsumo?' (sobreconsumo temprano)':''}`}`,
                res.alertaStockMinimo || res.alertaSobreconsumo ? 'warning' : 'success'
            );
            await cargarAlertasStock();
            await renderConsumos();
        } catch (err) { mostrarAlerta(err.message, 'error'); }
    };
}
return {MATERIALES:renderMateriales,PROVEEDORES:renderProveedores,COMPRAS:renderCompras,CONSUMOS:renderConsumos};
}
