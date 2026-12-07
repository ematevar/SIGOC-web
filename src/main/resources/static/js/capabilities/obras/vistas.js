import {montarHtmlSeguro} from '../../core/dom-seguro.js?v=fase3';
import {crearVisorCronograma} from './cronograma.js?v=fase3';
/** Vista de la capacidad con dependencias explicitas y revision de navegacion. */
export function crearVistasObras({api,sesion,moduleContainer,esVistaActual=()=>true,esc,hoyIso,mostrarAlerta,idObraInicial}){
async function renderObras() {
    const [obras, clientes] = await Promise.all([
        api('/api/obras'),
        api('/api/clientes').catch(() => [])
    ]);
    const puedeEscribir = sesion.rol === 'GERENTE';
    let editId = null;
    if(!esVistaActual())return;
    montarHtmlSeguro(moduleContainer, `
        ${puedeEscribir ? `
        <div class="card">
            <h3 id="obraFormTitulo">Registrar Obra</h3>
            <form id="formObra" class="form-grid">
                <div class="form-group"><label>Nombre *</label><input id="obNombre" required></div>
                <div class="form-group"><label>Cliente Registrado</label>
                    <select id="obIdCliente">
                        <option value="">-- Otro / ingreso manual --</option>
                        ${clientes.map(c => `<option value="${c.idCliente}">${esc(c.nombreRazonSocial)} (${esc(c.numeroDocumento)})</option>`).join('')}
                    </select>
                </div>
                <div class="form-group"><label>Razón Social Cliente *</label><input id="obCliente" required></div>
                <div class="form-group"><label>Ubicación</label><input id="obUbicacion"></div>
                <div class="form-group"><label>Presupuesto (S/) *</label><input id="obPresup" type="number" step="0.01" min="1" required></div>
                <div class="form-group"><label>Inicio Plan *</label><input id="obIni" type="date" required></div>
                <div class="form-group"><label>Fin Plan *</label><input id="obFin" type="date" required></div>
                <div class="form-group"><label>Estado</label>
                    <select id="obEstado">
                        <option value="Planificada">Planificada</option>
                        <option value="En Ejecución" selected>En Ejecución</option>
                        <option value="Suspendida">Suspendida</option>
                    </select>
                </div>
                <div class="form-group" style="display:flex;gap:8px;">
                    <button type="submit" class="btn btn-primary">Guardar</button>
                    <button type="button" id="btnObLimpiar" class="btn btn-secondary">Limpiar</button>
                </div>
            </form>
        </div>` : '<div class="alert alert-info">Vista de consulta (solo el Gerente puede crear, editar o cerrar obras).</div>'}
        <div class="card">
            <h3>Listado de Obras</h3>
            <div class="table-wrap"><table>
                <thead><tr><th>ID</th><th>Nombre</th><th>Cliente</th><th>Presupuesto</th><th>Planificación</th><th>Estado</th>${puedeEscribir ? '<th>Acciones</th>' : ''}</tr></thead>
                <tbody id="tbObras"></tbody>
            </table></div>
        </div>`);

    const tb = document.getElementById('tbObras');
    montarHtmlSeguro(tb, obras.map(o => `
        <tr>
            <td>${o.idObra}</td>
            <td>${esc(o.nombre)}</td>
            <td>${esc(o.cliente)}</td>
            <td>S/ ${Number(o.presupuestoTotal).toFixed(2)}</td>
            <td>${esc(o.fechaInicioPlan)} → ${esc(o.fechaFinPlan)}</td>
            <td><span class="badge ${o.operable ? 'badge-ok' : 'badge-info'}">${esc(o.estado)}</span></td>
            ${puedeEscribir ? `<td>
                ${o.operable ? `<button class="btn btn-secondary btn-sm" data-edit="${o.idObra}">Editar</button>` : ''}
                ${o.operable ? `<button class="btn btn-warning btn-sm" data-close="${o.idObra}">Cerrar</button>` : ''}
                <button class="btn btn-danger btn-sm" data-del="${o.idObra}">Eliminar</button>
            </td>` : ''}
        </tr>`).join(''));

    if (!puedeEscribir) return;

    const obIdCliente = document.getElementById('obIdCliente');
    const obCliente = document.getElementById('obCliente');
    obIdCliente.onchange = () => {
        const cli = clientes.find(c => String(c.idCliente) === obIdCliente.value);
        if (cli) {
            obCliente.value = cli.nombreRazonSocial;
            obCliente.readOnly = true;
        } else {
            obCliente.readOnly = false;
        }
    };

    document.getElementById('btnObLimpiar').onclick = () => {
        editId = null;
        document.getElementById('obraFormTitulo').textContent = 'Registrar Obra';
        document.getElementById('formObra').reset();
        obCliente.readOnly = false;
    };

    tb.querySelectorAll('[data-edit]').forEach(b => b.onclick = () => {
        const o = obras.find(x => x.idObra == b.dataset.edit);
        if (!o) return;
        editId = o.idObra;
        document.getElementById('obraFormTitulo').textContent = `Editar Obra #${editId}`;
        document.getElementById('obNombre').value = o.nombre;
        obIdCliente.value = o.idCliente ? String(o.idCliente) : '';
        obCliente.value = o.cliente;
        obCliente.readOnly = Boolean(o.idCliente);
        document.getElementById('obUbicacion').value = o.ubicacion || '';
        document.getElementById('obPresup').value = o.presupuestoTotal;
        document.getElementById('obIni').value = o.fechaInicioPlan;
        document.getElementById('obFin').value = o.fechaFinPlan;
        document.getElementById('obEstado').value = o.estado;
    });

    tb.querySelectorAll('[data-close]').forEach(b => b.onclick = async () => {
        if (!confirm('¿Cerrar obra definitivamente? No permitirá nuevos movimientos.')) return;
        try {
            await api(`/api/obras/${b.dataset.close}/cerrar`, { method: 'POST' });
            mostrarAlerta('Obra cerrada correctamente.');
            await renderObras();
        } catch (err) { mostrarAlerta(err.message, 'error'); }
    });

    tb.querySelectorAll('[data-del]').forEach(b => b.onclick = async () => {
        if (!confirm('¿Eliminar obra?')) return;
        try {
            await api(`/api/obras/${b.dataset.del}`, { method: 'DELETE' });
            mostrarAlerta('Obra eliminada.');
            await renderObras();
        } catch (err) { mostrarAlerta(err.message, 'error'); }
    });

    document.getElementById('formObra').onsubmit = async (e) => {
        e.preventDefault();
        try {
            const payload = {
                idCliente: obIdCliente.value ? Number(obIdCliente.value) : null,
                nombre: document.getElementById('obNombre').value.trim(),
                cliente: obCliente.value.trim(),
                ubicacion: document.getElementById('obUbicacion').value.trim(),
                presupuestoTotal: Number(document.getElementById('obPresup').value),
                fechaInicioPlan: document.getElementById('obIni').value,
                fechaFinPlan: document.getElementById('obFin').value,
                estado: document.getElementById('obEstado').value
            };
            if (editId) {
                await api(`/api/obras/${editId}`, { method: 'PUT', body: payload });
                mostrarAlerta('Obra actualizada.');
            } else {
                await api('/api/obras', { method: 'POST', body: payload });
                mostrarAlerta('Obra creada.');
            }
            await renderObras();
        } catch (err) { mostrarAlerta(err.message, 'error'); }
    };
}
async function renderPartidas() {
    const obras = await api('/api/obras');
    const materiales = await api('/api/materiales');
    const esAdmin = sesion.rol === 'GERENTE' || sesion.rol === 'RESIDENTE';
    let idObraSel = obras[0] ? obras[0].idObra : 0;

    if(!esVistaActual())return;
    montarHtmlSeguro(moduleContainer, `
        <div class="card">
            <div class="form-grid">
                <div class="form-group">
                    <label>Seleccionar Obra</label>
                    <select id="parObraSel">${obras.map(o => `<option value="${o.idObra}">${esc(o.nombre)}</option>`).join('')}</select>
                </div>
            </div>
        </div>
        ${esAdmin ? `
        <div class="card">
            <h3>Nueva Partida</h3>
            <div id="parPesoInfo" class="alert alert-info" style="margin-bottom:12px;padding:8px 12px;"></div>
            <form id="formPartida" class="form-grid">
                <div class="form-group"><label>Nombre *</label><input id="parNombre" required></div>
                <div class="form-group"><label>Unidad *</label><input id="parUnidad" list="parUnidadList" required placeholder="m3, m2, kg"><datalist id="parUnidadList"><option value="m2"><option value="m3"><option value="ml"><option value="kg"><option value="und"><option value="bls"><option value="glb"></datalist></div>
                <div class="form-group"><label>Metrado Plan. *</label><input id="parMetrado" type="number" step="0.01" min="0.01" required></div>
                <div class="form-group"><label>Peso Presup. (%) *</label><input id="parPeso" type="number" step="0.01" min="0.01" max="100" required></div>
                <div class="form-group"><button type="submit" class="btn btn-primary">Agregar Partida</button></div>
            </form>
        </div>` : ''}
        <div class="card">
            <h3>Partidas de la Obra</h3>
            ${!esAdmin ? `<div id="parPesoInfo" class="alert alert-info" style="margin-bottom:12px;padding:8px 12px;"></div>` : ''}
            <div class="table-wrap"><table>
                <thead><tr><th>ID</th><th>Nombre</th><th>Unidad</th><th>Metrado Plan.</th><th>Peso (%)</th><th>Acciones</th></tr></thead>
                <tbody id="tbPartidas"></tbody>
            </table></div>
        </div>
        <div id="cardPartidaMat" class="card hidden">
            <h3 id="tituloMatPartida">Materiales Presupuestados</h3>
            ${esAdmin ? `
            <form id="formMatPartida" class="form-grid" style="margin-bottom:14px;">
                <div class="form-group"><label>Material</label>
                    <select id="pmMaterial">${materiales.map(m => `<option value="${m.idMaterial}">${esc(m.nombre)} (${esc(m.unidadMedida)})</option>`).join('')}</select>
                </div>
                <div class="form-group"><label>Cantidad Presupuestada</label><input id="pmCant" type="number" step="0.01" min="0.01" required></div>
                <div class="form-group"><button type="submit" class="btn btn-primary">Asignar Material</button></div>
            </form>` : ''}
            <div class="table-wrap"><table>
                <thead><tr><th>Material</th><th>Cantidad Presupuestada</th><th>Acción</th></tr></thead>
                <tbody id="tbPartidaMats"></tbody>
            </table></div>
        </div>`);

    let idPartidaMatSel = null;

    async function cargarListaPartidas() {
        const pesoInfo = document.getElementById('parPesoInfo');
        if (!idObraSel) {
            montarHtmlSeguro(document.getElementById('tbPartidas'), '');
            if (pesoInfo) pesoInfo.textContent = 'Asignado: 0.00% · Disponible: 100.00% de 100%';
            return;
        }
        const partidas = await api(`/api/partidas?idObra=${idObraSel}`);
        const asignado = partidas.reduce((s, p) => s + Number(p.pesoPresupuestal || 0), 0);
        const disponible = Math.max(0, 100 - asignado);
        if (pesoInfo) {
            pesoInfo.textContent = `Asignado: ${asignado.toFixed(2)}% · Disponible: ${disponible.toFixed(2)}% de 100%`;
            pesoInfo.className = `alert ${asignado > 100 ? 'alert-error' : (disponible === 0 ? 'alert-warning' : 'alert-info')}`;
        }
        const tb = document.getElementById('tbPartidas');
        montarHtmlSeguro(tb, partidas.map(p => `
            <tr>
                <td>${p.idPartida}</td>
                <td>${esc(p.nombre)}</td>
                <td>${esc(p.unidadMedida)}</td>
                <td>${p.metradoPlanificado}</td>
                <td>${p.pesoPresupuestal}%</td>
                <td>
                    <button class="btn btn-secondary btn-sm" data-mats="${p.idPartida}" data-pnombre="${esc(p.nombre)}">Presupuesto Materiales</button>
                    ${esAdmin ? `<button class="btn btn-danger btn-sm" data-delp="${p.idPartida}">Eliminar</button>` : ''}
                </td>
            </tr>`).join(''));

        tb.querySelectorAll('[data-mats]').forEach(b => b.onclick = async () => {
            idPartidaMatSel = Number(b.dataset.mats);
            document.getElementById('tituloMatPartida').textContent = `Materiales Presupuestados — ${b.dataset.pnombre}`;
            document.getElementById('cardPartidaMat').classList.remove('hidden');
            await cargarMatsPartida();
        });
        tb.querySelectorAll('[data-delp]').forEach(b => b.onclick = async () => {
            if (!confirm('¿Eliminar partida?')) return;
            try {
                await api(`/api/partidas/${b.dataset.delp}`, { method: 'DELETE' });
                mostrarAlerta('Partida eliminada.');
                await cargarListaPartidas();
            } catch (err) { mostrarAlerta(err.message, 'error'); }
        });
    }

    async function cargarMatsPartida() {
        if (!idPartidaMatSel) return;
        const rows = await api(`/api/partidas/${idPartidaMatSel}/materiales`);
        const tb = document.getElementById('tbPartidaMats');
        montarHtmlSeguro(tb, rows.map(pm => {
            const mat = materiales.find(m => m.idMaterial === pm.idMaterial);
            return `<tr>
                <td>${esc(mat ? mat.nombre : 'Material #' + pm.idMaterial)}</td>
                <td>${pm.cantidadPresupuestada}</td>
                <td>${esAdmin ? `<button class="btn btn-danger btn-sm" data-delpm="${pm.idPartidaMaterial}">Quitar</button>` : '-'}</td>
            </tr>`;
        }).join(''));
        tb.querySelectorAll('[data-delpm]').forEach(b => b.onclick = async () => {
            try {
                await api(`/api/partidas/materiales/${b.dataset.delpm}`, { method: 'DELETE' });
                await cargarMatsPartida();
            } catch (err) { mostrarAlerta(err.message, 'error'); }
        });
    }

    document.getElementById('parObraSel').onchange = async (e) => {
        idObraSel = Number(e.target.value);
        document.getElementById('cardPartidaMat').classList.add('hidden');
        await cargarListaPartidas();
    };

    if (esAdmin) {
        const pmMatEl = document.getElementById('pmMaterial');
        const pmCantLbl = document.getElementById('pmCant')?.closest('.form-group')?.querySelector('label');
        const actualizarUnidadMatPartida = () => {
            const mat = materiales.find(m => m.idMaterial === Number(pmMatEl?.value));
            if (pmCantLbl) {
                pmCantLbl.textContent = mat?.unidadMedida ? `Cantidad Presupuestada (${mat.unidadMedida})` : 'Cantidad Presupuestada';
            }
        };
        if (pmMatEl) {
            pmMatEl.onchange = actualizarUnidadMatPartida;
            actualizarUnidadMatPartida();
        }
        document.getElementById('formPartida').onsubmit = async (e) => {
            e.preventDefault();
            try {
                await api('/api/partidas', {
                    method: 'POST',
                    body: {
                        idObra: idObraSel,
                        nombre: document.getElementById('parNombre').value.trim(),
                        unidadMedida: document.getElementById('parUnidad').value.trim(),
                        metradoPlanificado: Number(document.getElementById('parMetrado').value),
                        pesoPresupuestal: Number(document.getElementById('parPeso').value)
                    }
                });
                mostrarAlerta('Partida creada.');
                e.target.reset();
                await cargarListaPartidas();
            } catch (err) { mostrarAlerta(err.message, 'error'); }
        };
        document.getElementById('formMatPartida').onsubmit = async (e) => {
            e.preventDefault();
            try {
                await api(`/api/partidas/${idPartidaMatSel}/materiales`, {
                    method: 'POST',
                    body: {
                        idMaterial: Number(document.getElementById('pmMaterial').value),
                        cantidadPresupuestada: Number(document.getElementById('pmCant').value)
                    }
                });
                mostrarAlerta('Material asignado a la partida.');
                document.getElementById('pmCant').value = '';
                await cargarMatsPartida();
            } catch (err) { mostrarAlerta(err.message, 'error'); }
        };
    }

    await cargarListaPartidas();
}
async function renderAvances() {
    const obras = await api('/api/obras');
    const esResidente = sesion.rol === 'RESIDENTE';
    let idObra = obras.some(o=>o.idObra===idObraInicial)?idObraInicial:(obras[0]?.idObra??0);

    if(!esVistaActual())return;
    montarHtmlSeguro(moduleContainer, `
        <div class="card">
            <div class="form-grid">
                <div class="form-group"><label>Obra</label>
                    <select id="avObra">${obras.map(o => `<option value="${o.idObra}">${esc(o.nombre)}</option>`).join('')}</select>
                </div>
                <div class="form-group">
                    <label>Avance Físico Ponderado de Obra</label>
                    <div class="progress-track"><div id="avBar" class="progress-fill" style="width:0%"></div></div>
                    <small id="avPctTxt" style="font-weight:700;color:var(--navy);">0%</small>
                </div>
            </div>
        </div>
        <section id="visorCronograma" class="card gantt" aria-label="Cronograma de la obra" aria-live="polite"><p>Cargando cronograma…</p></section>
        ${esResidente ? `
        <div class="card">
            <h3>Registrar Avance de Partida (RF-05)</h3>
            <form id="formAvance" class="form-grid">
                <div class="form-group"><label>Partida</label><select id="avPartida"></select></div>
                <div class="form-group"><label>Fecha Reporte</label><input id="avFecha" type="date" value="${hoyIso()}" required></div>
                <div class="form-group"><label for="avMetodo">Registrar mediante</label><select id="avMetodo"><option value="PORCENTAJE">Porcentaje acumulado</option><option value="METRADO">Metrado ejecutado acumulado</option></select></div>
                <div class="form-group"><label>% Avance (0 - 100)</label><input id="avPct" type="number" step="0.01" min="0" max="100" required></div>
                <div class="form-group hidden" id="avMetradoGrupo"><label for="avMetrado">Metrado ejecutado acumulado</label><input id="avMetrado" type="number" min="0" step="0.0001"></div>
                <div class="form-group"><label>Observaciones</label><input id="avObs"></div>
                <div class="form-group"><button type="submit" class="btn btn-primary">Registrar Avance</button></div>
            </form>
            <div id="avPartidaInfo" class="alert alert-info" style="margin-top:10px;padding:8px 12px;"></div>
        </div>` : '<div class="alert alert-info">Vista de solo lectura: solo el Residente de Obra registra avances físicos (RF-05).</div>'}
        <div class="card">
            <h3>Historial de Avances</h3>
            <div class="table-wrap"><table>
                <thead><tr><th>ID</th><th>Partida</th><th>Fecha</th><th>% Avance</th><th>Metrado acumulado</th><th>Observaciones</th></tr></thead>
                <tbody id="tbAvances"></tbody>
            </table></div>
        </div>`);

    let solicitudAvances = 0;
    document.getElementById('avObra').value=String(idObra);
    const actualizarCronograma = crearVisorCronograma({contenedor: document.getElementById('visorCronograma'),
        api, esc, hoyIso, sesion, esVistaActual, recargar: cargarAvancesObra, mostrarAlerta});
    async function cargarAvancesObra() {
        const solicitud = ++solicitudAvances;
        const contenedor = document.getElementById('visorCronograma');
        if (!idObra) {
            contenedor.textContent = 'No hay obras registradas. Crea una obra y sus partidas para comenzar el cronograma.';
            return;
        }
        contenedor.setAttribute('aria-busy', 'true');
        contenedor.inert = true;
        try {
        const [partidas, pond, lista, proyeccion] = await Promise.all([
            api(`/api/partidas?idObra=${idObra}`),
            api(`/api/avances/obra/${idObra}`),
            api(`/api/avances?idObra=${idObra}`),
            api(`/api/avances/obra/${idObra}/cronograma`)
        ]);
        if (!esVistaActual() || solicitud !== solicitudAvances) return;
        actualizarCronograma(obras.find(o => o.idObra === idObra), partidas, lista, proyeccion);
        const pct = Number(pond.avanceAcumulado || 0);
        document.getElementById('avBar').style.width = `${Math.min(100, pct)}%`;
        document.getElementById('avPctTxt').textContent = `${pct.toFixed(2)}%`;
        const avPartida = document.getElementById('avPartida');
        const actualizarInfoPartidaAvance = () => {
            const infoEl = document.getElementById('avPartidaInfo');
            if (!avPartida || !infoEl) return;
            const idPartida = Number(avPartida.value);
            const par = partidas.find(p => p.idPartida === idPartida);
            if (!par) {
                infoEl.textContent = 'No hay partidas registradas en esta obra.';
                return;
            }
            const avPrevio = lista
                .filter(a => a.idPartida === idPartida)
                .reduce((mx, a) => Math.max(mx, Number(a.porcentajeAvance || 0)), 0);
            const metradoEl=document.getElementById('avMetrado');
            if(metradoEl) {
                metradoEl.max=String(par.metradoPlanificado);
                if(document.getElementById('avMetodo').value==='METRADO'&&metradoEl.value!=='')
                    document.getElementById('avPct').value=(Number(metradoEl.value)*100/Number(par.metradoPlanificado)).toFixed(2);
            }
            infoEl.textContent = `Avance acumulado actual: ${avPrevio.toFixed(2)}% — el nuevo porcentaje debe ser mayor o igual · Metrado planificado: ${par.metradoPlanificado} ${par.unidadMedida || ''}`.trim();
        };
        if (avPartida) {
            montarHtmlSeguro(avPartida, partidas.map(p => `<option value="${p.idPartida}">${esc(p.nombre)} (Peso ${p.pesoPresupuestal}%)</option>`).join(''));
            avPartida.onchange = actualizarInfoPartidaAvance;
            if(document.getElementById('avMetrado'))document.getElementById('avMetrado').oninput=actualizarInfoPartidaAvance;
            actualizarInfoPartidaAvance();
        }
        montarHtmlSeguro(document.getElementById('tbAvances'), lista.map(a => {
            const p = partidas.find(x => x.idPartida === a.idPartida);
            return `<tr><td>${a.idAvance}</td><td>${esc(p ? p.nombre : a.idPartida)}</td><td>${esc(a.fechaReporte)}</td><td><strong>${a.porcentajeAvance}%</strong></td><td>${a.metradoEjecutado==null?'Sin medición directa':`${esc(a.metradoEjecutado)} ${esc(p?.unidadMedida??'')}`}</td><td>${esc(a.observaciones)}</td></tr>`;
        }).join(''));
        } catch (error) {
            if (!esVistaActual() || solicitud !== solicitudAvances) return;
            montarHtmlSeguro(contenedor, '<p role="alert">No se pudo cargar el cronograma.</p><button type="button" class="btn btn-secondary" id="ganttReintentar">Reintentar</button>');
            contenedor.querySelector('button').onclick = cargarAvancesObra;
            mostrarAlerta(error.message, 'error');
        } finally {
            if (solicitud === solicitudAvances) {
                contenedor.removeAttribute('aria-busy');
                contenedor.inert = false;
            }
        }
    }

    document.getElementById('avObra').onchange = async (e) => {
        idObra = Number(e.target.value);
        await cargarAvancesObra();
    };
    if (esResidente) {
        document.getElementById('avMetodo').onchange=e=>{
            const porMetrado=e.target.value==='METRADO';
            document.getElementById('avMetradoGrupo').classList.toggle('hidden',!porMetrado);
            document.getElementById('avMetrado').required=porMetrado;
            document.getElementById('avPct').required=!porMetrado;
            document.getElementById('avPct').disabled=porMetrado;
            document.getElementById('avPartida').dispatchEvent(new Event('change'));
        };
        document.getElementById('formAvance').onsubmit = async (e) => {
            e.preventDefault();
            try {
                const res = await api('/api/avances', {
                    method: 'POST',
                    body: {
                        idPartida: Number(document.getElementById('avPartida').value),
                        fechaReporte: document.getElementById('avFecha').value,
                        ...(document.getElementById('avMetodo').value==='METRADO'?{metradoEjecutado:Number(document.getElementById('avMetrado').value)}:{porcentajeAvance:Number(document.getElementById('avPct').value)}),
                        observaciones: document.getElementById('avObs').value.trim()
                    }
                });
                mostrarAlerta(`Avance registrado. Avance acumulado de obra: ${res.avanceObra}%`);
                await cargarAvancesObra();
            } catch (err) { mostrarAlerta(err.message, 'error'); }
        };
    }
    await cargarAvancesObra();
}
return {OBRAS:renderObras,PARTIDAS:renderPartidas,AVANCES:renderAvances};
}
