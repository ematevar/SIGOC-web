import {montarHtmlSeguro} from '../../core/dom-seguro.js?v=fase3';
/** Personal y asistencia; conserva los aportes de UI del equipo. */
export function crearVistasPersonal({api,sesion,moduleContainer,esVistaActual=()=>true,esc,hoyIso,mostrarAlerta}){
async function renderPersonal() {
    const empleados = await api('/api/empleados');
    const esAdmin = sesion.rol === 'GERENTE' || sesion.rol === 'RESIDENTE';
    if(!esVistaActual())return;
    montarHtmlSeguro(moduleContainer, `
        ${esAdmin ? `
        <div class="card">
            <h3>Registrar Trabajador</h3>
            <form id="formEmp" class="form-grid">
                <div class="form-group"><label>Nombres y Apellidos *</label><input id="emNombre" required></div>
                <div class="form-group"><label>DNI (8 dígitos) *</label><input id="emDni" maxlength="8" required></div>
                <div class="form-group"><label>Cargo *</label><input id="emCargo" required placeholder="Operario, Oficial, Peón"></div>
                <div class="form-group"><label>Jornal Diario (S/) *</label><input id="emJornal" type="number" step="0.01" min="0.01" required></div>
                <div class="form-group"><label>Fecha Ingreso *</label><input id="emFecha" type="date" value="${hoyIso()}" required></div>
                <div class="form-group"><button type="submit" class="btn btn-primary">Guardar</button></div>
            </form>
        </div>` : ''}
        <div class="card">
            <h3>Personal Activo</h3>
            <div class="table-wrap"><table>
                <thead><tr><th>ID</th><th>DNI</th><th>Nombres</th><th>Cargo</th><th>Jornal Diario</th><th>Ingreso</th>${esAdmin ? '<th>Acción</th>' : ''}</tr></thead>
                <tbody>${empleados.map(e => `<tr><td>${e.idEmpleado}</td><td>${esc(e.dni)}</td><td>${esc(e.nombresApellidos)}</td><td>${esc(e.cargo)}</td><td>S/ ${Number(e.jornalDiario).toFixed(2)}</td><td>${esc(e.fechaIngreso)}</td>${esAdmin ? `<td><button class="btn btn-danger btn-sm" data-delem="${e.idEmpleado}">Eliminar</button></td>` : ''}</tr>`).join('')}</tbody>
            </table></div>
        </div>`);

    if (esAdmin) {
        document.querySelectorAll('[data-delem]').forEach(b => b.onclick = async () => {
            if (!confirm('¿Eliminar trabajador?')) return;
            try {
                await api(`/api/empleados/${b.dataset.delem}`, { method: 'DELETE' });
                mostrarAlerta('Trabajador eliminado.');
                await renderPersonal();
            } catch (err) { mostrarAlerta(err.message, 'error'); }
        });
        document.getElementById('formEmp').onsubmit = async (e) => {
            e.preventDefault();
            try {
                await api('/api/empleados', {
                    method: 'POST',
                    body: {
                        nombresApellidos: document.getElementById('emNombre').value.trim(),
                        dni: document.getElementById('emDni').value.trim(),
                        cargo: document.getElementById('emCargo').value.trim(),
                        jornalDiario: Number(document.getElementById('emJornal').value),
                        fechaIngreso: document.getElementById('emFecha').value
                    }
                });
                mostrarAlerta('Trabajador registrado.');
                await renderPersonal();
            } catch (err) { mostrarAlerta(err.message, 'error'); }
        };
    }
}

async function renderAsistencia() {
    const [empleados, obras, asistencias] = await Promise.all([
        api('/api/empleados'), api('/api/obras'), api('/api/asistencias')
    ]);
    const esResidente = sesion.rol === 'RESIDENTE';
    const obrasActivas = obras.filter(o => o.operable);
    const empMap = new Map(empleados.map(e => [e.idEmpleado, e]));
    const obraMap = new Map(obras.map(o => [o.idObra, o]));
    if(!esVistaActual())return;
    montarHtmlSeguro(moduleContainer, `
        ${esResidente ? `
        <div class="card">
            <h3>Control Rápido de Asistencia Diaria (RF-11)</h3>
            <form id="formAsisLote">
                <div class="form-grid" style="margin-bottom:12px;">
                    <div class="form-group"><label>Obra</label><select id="asObra">${obrasActivas.map(o => `<option value="${o.idObra}">${esc(o.nombre)}</option>`).join('')}</select></div>
                    <div class="form-group"><label>Fecha</label><input id="asFecha" type="date" value="${hoyIso()}" required></div>
                </div>
                <div class="table-wrap"><table>
                    <thead><tr><th>Incluir</th><th>Trabajador</th><th>DNI</th><th>Cargo</th><th>Estado</th><th>Entrada</th><th>Salida</th></tr></thead>
                    <tbody id="tbAsisMatrix">
                        ${empleados.map(e => `
                            <tr data-emp="${e.idEmpleado}">
                                <td><input type="checkbox" class="as-chk" checked></td>
                                <td>${esc(e.nombresApellidos)}</td>
                                <td>${esc(e.dni)}</td>
                                <td>${esc(e.cargo)}</td>
                                <td>
                                    <select class="as-est">
                                        <option value="PRESENTE" selected>PRESENTE</option>
                                        <option value="TARDANZA">TARDANZA</option>
                                        <option value="FALTA">FALTA</option>
                                        <option value="PERMISO">PERMISO</option>
                                    </select>
                                </td>
                                <td><input type="time" class="as-ent" value="08:00"></td>
                                <td><input type="time" class="as-sal" value="17:00"></td>
                            </tr>`).join('')}
                    </tbody>
                </table></div>
                <div style="margin-top:12px;">
                    <button type="submit" class="btn btn-primary">Registrar Asistencia del Día</button>
                </div>
            </form>
        </div>` : '<div class="alert alert-info">Vista de solo lectura: solo el Residente de Obra registra asistencia diaria (RF-11).</div>'}
        <div class="card">
            <h3>Asistencias Registradas</h3>
            <div class="table-wrap"><table>
                <thead><tr><th>ID</th><th>Trabajador</th><th>Obra</th><th>Fecha</th><th>Estado</th><th>Entrada</th><th>Salida</th></tr></thead>
                <tbody>${asistencias.map(a => {
                    const emp = empMap.get(a.idEmpleado);
                    const obr = obraMap.get(a.idObra);
                    const empTxt = emp ? `${esc(emp.nombresApellidos)} <small style="color:var(--muted,#64748b);">(${esc(emp.cargo)})</small>` : `#${a.idEmpleado}`;
                    const obraTxt = esc(obr ? obr.nombre : `#${a.idObra}`);
                    return `<tr><td>${a.idAsistencia}</td><td>${empTxt}</td><td>${obraTxt}</td><td>${esc(a.fecha)}</td><td><span class="badge badge-info">${esc(a.estado)}</span></td><td>${esc(a.horaEntrada || '-')}</td><td>${esc(a.horaSalida || '-')}</td></tr>`;
                }).join('')}</tbody>
            </table></div>
        </div>`);

    if (!esResidente) return;

    document.querySelectorAll('#tbAsisMatrix tr').forEach(tr => {
        const sel = tr.querySelector('.as-est');
        const ent = tr.querySelector('.as-ent');
        const sal = tr.querySelector('.as-sal');
        const actualizarHoras = () => {
            const sinHoras = sel.value === 'FALTA' || sel.value === 'PERMISO';
            ent.disabled = sinHoras;
            sal.disabled = sinHoras;
            if (sinHoras) {
                ent.value = '';
                sal.value = '';
            } else if (!ent.value) {
                ent.value = '08:00';
                sal.value = '17:00';
            }
        };
        sel.onchange = actualizarHoras;
    });

    document.getElementById('formAsisLote').onsubmit = async (e) => {
        e.preventDefault();
        try {
            const filas = Array.from(document.querySelectorAll('#tbAsisMatrix tr'))
                .filter(tr => tr.querySelector('.as-chk').checked)
                .map(tr => {
                    const estado = tr.querySelector('.as-est').value;
                    const sinHoras = estado === 'FALTA' || estado === 'PERMISO';
                    return {
                        idEmpleado: Number(tr.dataset.emp),
                        estado,
                        horaEntrada: sinHoras ? null : (tr.querySelector('.as-ent').value || null),
                        horaSalida: sinHoras ? null : (tr.querySelector('.as-sal').value || null)
                    };
                });
            const res = await api('/api/asistencias/lote', {
                method: 'POST',
                body: {
                    idObra: Number(document.getElementById('asObra').value),
                    fecha: document.getElementById('asFecha').value,
                    filas
                }
            });
            mostrarAlerta(`Asistencia registrada (${res.length} trabajadores).`);
            await renderAsistencia();
        } catch (err) { mostrarAlerta(err.message, 'error'); }
    };
}

async function renderProduccion() {
    const [empleados, obras, lista] = await Promise.all([
        api('/api/empleados'), api('/api/obras'), api('/api/produccion')
    ]);
    const esResidente = sesion.rol === 'RESIDENTE';
    const partidasAll = [];
    for (const o of obras) {
        const ps = await api(`/api/partidas?idObra=${o.idObra}`);
        ps.forEach(p => partidasAll.push({ ...p, obraNombre: o.nombre }));
    }
    const empMap = new Map(empleados.map(e => [e.idEmpleado, e]));
    const partMap = new Map(partidasAll.map(p => [p.idPartida, p]));

    if(!esVistaActual())return;
    montarHtmlSeguro(moduleContainer, `
        ${esResidente ? `
        <div class="card">
            <h3>Registrar Producción por Trabajador y Partida (RF-12)</h3>
            <form id="formProd" class="form-grid">
                <div class="form-group"><label>Trabajador</label><select id="pdEmp">${empleados.map(e => `<option value="${e.idEmpleado}">${esc(e.nombresApellidos)}</option>`).join('')}</select></div>
                <div class="form-group"><label>Partida</label><select id="pdPar">${partidasAll.map(p => `<option value="${p.idPartida}">${esc(p.obraNombre)} — ${esc(p.nombre)}${p.unidadMedida ? ` (${esc(p.unidadMedida)})` : ''}</option>`).join('')}</select></div>
                <div class="form-group"><label>Fecha</label><input id="pdFecha" type="date" value="${hoyIso()}" required></div>
                <div class="form-group"><label>Cantidad Producida *</label><input id="pdCant" type="number" step="0.01" min="0.01" required></div>
                <div class="form-group"><button type="submit" class="btn btn-primary">Registrar Producción</button></div>
            </form>
        </div>` : '<div class="alert alert-info">Vista de solo lectura: solo el Residente de Obra registra producción diaria (RF-12).</div>'}
        <div class="card">
            <h3>Historial de Producción</h3>
            <div class="table-wrap"><table>
                <thead><tr><th>ID</th><th>Trabajador</th><th>Partida</th><th>Fecha</th><th>Cantidad</th></tr></thead>
                <tbody>${lista.map(p => {
                    const emp = empMap.get(p.idEmpleado);
                    const par = partMap.get(p.idPartida);
                    const empTxt = emp ? emp.nombresApellidos : `#${p.idEmpleado}`;
                    const parTxt = par ? `${par.obraNombre} — ${par.nombre}` : `#${p.idPartida}`;
                    const cantTxt = `${Number(p.cantidadProducida).toFixed(2)}${par?.unidadMedida ? ` ${esc(par.unidadMedida)}` : ''}`;
                    return `<tr><td>${p.idProduccion}</td><td>${esc(empTxt)}</td><td>${esc(parTxt)}</td><td>${esc(p.fecha)}</td><td>${cantTxt}</td></tr>`;
                }).join('')}</tbody>
            </table></div>
        </div>`);

    if (!esResidente) return;
    const pdParEl = document.getElementById('pdPar');
    const pdCantLbl = document.getElementById('pdCant')?.closest('.form-group')?.querySelector('label');
    const actualizarUnidadProd = () => {
        const par = partMap.get(Number(pdParEl.value));
        if (pdCantLbl) {
            pdCantLbl.textContent = par?.unidadMedida ? `Cantidad Producida (${par.unidadMedida}) *` : 'Cantidad Producida *';
        }
    };
    pdParEl.onchange = actualizarUnidadProd;
    actualizarUnidadProd();

    document.getElementById('formProd').onsubmit = async (e) => {
        e.preventDefault();
        try {
            await api('/api/produccion', {
                method: 'POST',
                body: {
                    idEmpleado: Number(document.getElementById('pdEmp').value),
                    idPartida: Number(document.getElementById('pdPar').value),
                    fecha: document.getElementById('pdFecha').value,
                    cantidadProducida: Number(document.getElementById('pdCant').value)
                }
            });
            mostrarAlerta('Producción registrada.');
            await renderProduccion();
        } catch (err) { mostrarAlerta(err.message, 'error'); }
    };
}


return {PERSONAL:renderPersonal,ASISTENCIA:renderAsistencia,PRODUCCION:renderProduccion};
}
