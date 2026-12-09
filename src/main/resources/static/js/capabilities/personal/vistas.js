import {montarHtmlSeguro} from '../../core/dom-seguro.js?v=fase3';
import {abrirEnrolamiento,olvidarConsentimiento} from './enrolamiento-facial.js?v=fase3';
import {plantillaMarcacion,activarMarcacion} from './marcacion-facial.js?v=fase3';
import {num,fecha,soles,filasOVacio} from '../../core/formato.js?v=fase3';

/** Personal y asistencia; conserva los aportes de UI del equipo. */
export function crearVistasPersonal({api,sesion,moduleContainer,esVistaActual=()=>true,esc,hoyIso,mostrarAlerta}){
async function renderPersonal() {
    const empleados = await api('/api/empleados');
    const esAdmin = sesion.rol === 'GERENTE' || sesion.rol === 'RESIDENTE';
    // null: la biometría no está disponible; el resto del módulo sigue funcionando.
    const rostros = esAdmin ? await api('/api/empleados/rostros').catch(() => null) : null;
    const enrolados = new Set((rostros || []).map(r => r.idEmpleado));
    const celdaRostro = e => {
        if (!rostros) return '<span class="badge badge-warn">No disponible</span>';
        const registrado = enrolados.has(e.idEmpleado);
        return `<span class="badge ${registrado ? 'badge-ok' : 'badge-info'}">${registrado ? 'Registrado' : 'Sin registro'}</span>
            <button type="button" class="btn btn-secondary btn-sm" data-rostro="${e.idEmpleado}">${registrado ? 'Actualizar' : 'Registrar rostro'}</button>
            ${registrado ? `<button type="button" class="btn btn-danger btn-sm" data-revocar="${e.idEmpleado}">Revocar</button>` : ''}`;
    };
    if(!esVistaActual())return;
    montarHtmlSeguro(moduleContainer, `
        ${esAdmin ? `
        <div class="card">
            <h3 id="emTitulo">Registrar Trabajador</h3>
            <form id="formEmp" class="form-grid">
                <div class="form-group"><label>Nombres y Apellidos *</label><input id="emNombre" maxlength="120" required></div>
                <div class="form-group"><label>DNI (8 dígitos) *</label><input id="emDni" maxlength="8" inputmode="numeric" autocomplete="off" required placeholder="12345678"></div>
                <div class="form-group"><label>Cargo *</label><input id="emCargo" maxlength="60" required placeholder="Operario, Oficial, Peón"></div>
                <div class="form-group"><label>Jornal Diario (S/) *</label><input id="emJornal" type="number" step="0.01" min="0.01" required></div>
                <div class="form-group"><label>Fecha Ingreso *</label><input id="emFecha" type="date" value="${hoyIso()}" required></div>
                <div class="form-group"><button type="submit" class="btn btn-primary">Guardar</button>
                    <button type="button" id="emCancelar" class="btn btn-secondary hidden">Cancelar edición</button></div>
            </form>
        </div>` : ''}
        <div class="card">
            <h3>Personal Activo</h3>
            <div class="table-wrap table-stack"><table>
                <thead><tr><th>ID</th><th>DNI</th><th>Nombres</th><th>Cargo</th><th>Jornal Diario</th><th>Ingreso</th>${esAdmin ? '<th>Rostro</th><th>Acción</th>' : ''}</tr></thead>
                <tbody>${filasOVacio(empleados, e => `<tr><td data-label="ID">${e.idEmpleado}</td><td data-label="DNI">${esc(e.dni)}</td><td data-label="Nombres">${esc(e.nombresApellidos)}</td><td data-label="Cargo">${esc(e.cargo)}</td><td data-label="Jornal">${soles(e.jornalDiario)}</td><td data-label="Ingreso">${fecha(e.fechaIngreso)}</td>${esAdmin ? `<td data-label="Rostro">${celdaRostro(e)}</td><td data-label="Acción"><button class="btn btn-secondary btn-sm" data-editem="${e.idEmpleado}">Editar</button>
                    <button class="btn btn-danger btn-sm" data-delem="${e.idEmpleado}">Eliminar</button></td>` : ''}</tr>`, esAdmin ? 8 : 6, 'Aún no hay trabajadores registrados.')}</tbody>
            </table></div>
        </div>`);

    if (esAdmin) {
        const porId = new Map(empleados.map(e => [e.idEmpleado, e]));
        document.querySelectorAll('[data-rostro]').forEach(b => b.onclick = () => abrirEnrolamiento({
            empleado: porId.get(Number(b.dataset.rostro)), sesion, api, esc, esVistaActual,
            alRegistrar: async () => {
                mostrarAlerta('Rostro registrado.');
                await renderPersonal();
            }
        }));
        document.querySelectorAll('[data-revocar]').forEach(b => b.onclick = async () => {
            if (!confirm('¿Revocar el registro facial? El vector biométrico se eliminará.')) return;
            try {
                const id = Number(b.dataset.revocar);
                await api(`/api/empleados/${id}/rostro`, { method: 'DELETE' });
                olvidarConsentimiento(sesion, id);
                mostrarAlerta('Registro facial revocado.');
                await renderPersonal();
            } catch (err) { mostrarAlerta(err.message, 'error'); }
        });
        let editId = null;
        const titulo = document.getElementById('emTitulo');
        const cancelar = document.getElementById('emCancelar');
        cancelar.onclick = () => {
            editId = null;
            document.getElementById('formEmp').reset();
            document.getElementById('emFecha').value = hoyIso();
            titulo.textContent = 'Registrar Trabajador';
            cancelar.classList.add('hidden');
        };
        document.querySelectorAll('[data-editem]').forEach(b => b.onclick = () => {
            const e = porId.get(Number(b.dataset.editem));
            if (!e) return;
            editId = e.idEmpleado;
            document.getElementById('emNombre').value = e.nombresApellidos || '';
            document.getElementById('emDni').value = e.dni || '';
            document.getElementById('emCargo').value = e.cargo || '';
            document.getElementById('emJornal').value = e.jornalDiario ?? '';
            document.getElementById('emFecha').value = e.fechaIngreso || hoyIso();
            titulo.textContent = `Editar Trabajador: ${e.nombresApellidos}`;
            cancelar.classList.remove('hidden');
            document.getElementById('formEmp').scrollIntoView({block: 'center', behavior: 'smooth'});
            document.getElementById('emNombre').focus({preventScroll: true});
        });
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
                await api(editId ? `/api/empleados/${editId}` : '/api/empleados', {
                    method: editId ? 'PUT' : 'POST',
                    body: {
                        nombresApellidos: document.getElementById('emNombre').value.trim(),
                        dni: document.getElementById('emDni').value.trim(),
                        cargo: document.getElementById('emCargo').value.trim(),
                        jornalDiario: Number(document.getElementById('emJornal').value),
                        fechaIngreso: document.getElementById('emFecha').value
                    }
                });
                mostrarAlerta(editId ? 'Trabajador actualizado.' : 'Trabajador registrado.');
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
    const marca = (hora, metodo, confianza) => !hora ? '-' : `${esc(hora.slice(0, 5))}
        <span class="badge ${metodo === 'FACIAL' ? 'badge-ok' : 'badge-info'}"${confianza != null ? ` title="Similitud ${Number(confianza).toFixed(2)}"` : ''}>${metodo === 'FACIAL' ? 'Facial' : 'Manual'}</span>`;
    const filasAsistencia = lista => filasOVacio(lista, a => {
        const emp = empMap.get(a.idEmpleado);
        const obr = obraMap.get(a.idObra);
        const empTxt = emp ? `${esc(emp.nombresApellidos)} <small style="color:var(--muted,#64748b);">(${esc(emp.cargo)})</small>` : `#${a.idEmpleado}`;
        const obraTxt = esc(obr ? obr.nombre : `#${a.idObra}`);
        return `<tr><td data-label="ID">${a.idAsistencia}</td><td data-label="Trabajador">${empTxt}</td><td data-label="Obra">${obraTxt}</td><td data-label="Fecha">${fecha(a.fecha)}</td><td data-label="Estado"><span class="badge badge-info">${esc(a.estado)}</span></td><td data-label="Entrada">${marca(a.horaEntrada, a.metodoEntrada, a.confianzaEntrada)}</td><td data-label="Salida">${marca(a.horaSalida, a.metodoSalida, a.confianzaSalida)}</td></tr>`;
    }, 7, 'No hay asistencias para el filtro elegido.');
    montarHtmlSeguro(moduleContainer, `
        ${esResidente ? `
        ${plantillaMarcacion({ obras: obrasActivas, esc })}
        <div class="card" id="cardAsisManual">
            <h3>Control Rápido de Asistencia Diaria (RF-11)</h3>
            <form id="formAsisLote">
                <div class="form-grid" style="margin-bottom:12px;">
                    <div class="form-group"><label>Obra</label><select id="asObra">${obrasActivas.map(o => `<option value="${o.idObra}">${esc(o.nombre)}</option>`).join('')}</select></div>
                    <div class="form-group"><label>Fecha</label><input id="asFecha" type="date" value="${hoyIso()}" required></div>
                </div>
                <div class="alert alert-info hidden" id="asAvisoFacial">Los trabajadores con marca facial en esta obra y fecha quedan sin seleccionar. Márcalos solo para corregir: las horas que cambies pasarán a registro manual.</div>
                <div class="table-wrap table-stack"><table>
                    <thead><tr><th>Incluir</th><th>Trabajador</th><th>DNI</th><th>Cargo</th><th>Estado</th><th>Entrada</th><th>Salida</th></tr></thead>
                    <tbody id="tbAsisMatrix">
                        ${empleados.map(e => `
                            <tr data-emp="${e.idEmpleado}">
                                <td data-label="Incluir"><input type="checkbox" class="as-chk" aria-label="Incluir a ${esc(e.nombresApellidos)}" checked></td>
                                <td data-label="Trabajador">${esc(e.nombresApellidos)} <span class="badge badge-ok as-facial hidden">Facial</span></td>
                                <td data-label="DNI">${esc(e.dni)}</td>
                                <td data-label="Cargo">${esc(e.cargo)}</td>
                                <td data-label="Estado">
                                    <select class="as-est">
                                        <option value="PRESENTE" selected>PRESENTE</option>
                                        <option value="TARDANZA">TARDANZA</option>
                                        <option value="FALTA">FALTA</option>
                                        <option value="PERMISO">PERMISO</option>
                                    </select>
                                </td>
                                <td data-label="Entrada"><input type="time" class="as-ent" value="08:00"></td>
                                <td data-label="Salida"><input type="time" class="as-sal" value="17:00"></td>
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
            <div class="filtro-tabla">
                <label for="asFiltroObra">Obra</label>
                <select id="asFiltroObra"><option value="">Todas las obras</option>${obras.map(o => `<option value="${o.idObra}">${esc(o.nombre)}</option>`).join('')}</select>
                <label for="asFiltroDesde">Desde</label><input id="asFiltroDesde" type="date">
                <label for="asFiltroHasta">Hasta</label><input id="asFiltroHasta" type="date">
                <button type="button" id="asFiltroLimpiar" class="btn btn-secondary btn-sm">Ver todas</button>
                <small id="asFiltroTotal"></small>
            </div>
            <div class="table-wrap table-stack"><table>
                <thead><tr><th>ID</th><th>Trabajador</th><th>Obra</th><th>Fecha</th><th>Estado</th><th>Entrada</th><th>Salida</th></tr></thead>
                <tbody id="tbAsistencias"></tbody>
            </table></div>
        </div>`);

    // Filtro solo en pantalla: el backend ya devuelve el listado completo.
    let registradas = asistencias;
    const pintarAsistencias = () => {
        const idObra = Number(document.getElementById('asFiltroObra').value);
        const desde = document.getElementById('asFiltroDesde').value;
        const hasta = document.getElementById('asFiltroHasta').value;
        const lista = registradas.filter(a => (!idObra || a.idObra === idObra)
            && (!desde || a.fecha >= desde) && (!hasta || a.fecha <= hasta));
        montarHtmlSeguro(document.getElementById('tbAsistencias'), filasAsistencia(lista));
        document.getElementById('asFiltroTotal').textContent = `${lista.length} de ${registradas.length} registros`;
    };
    ['asFiltroObra', 'asFiltroDesde', 'asFiltroHasta'].forEach(id => document.getElementById(id).onchange = pintarAsistencias);
    document.getElementById('asFiltroLimpiar').onclick = () => {
        document.getElementById('asFiltroObra').value = '';
        document.getElementById('asFiltroDesde').value = '';
        document.getElementById('asFiltroHasta').value = '';
        pintarAsistencias();
    };
    pintarAsistencias();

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

    // Evita que el lote sobrescriba sin querer las marcas faciales (el servidor permite corregirlas).
    const protegerMarcasFaciales = () => {
        const idObra = Number(document.getElementById('asObra').value);
        const fecha = document.getElementById('asFecha').value;
        let hayFaciales = false;
        document.querySelectorAll('#tbAsisMatrix tr').forEach(tr => {
            const previa = registradas.find(a => a.idEmpleado === Number(tr.dataset.emp)
                && a.idObra === idObra && a.fecha === fecha
                && (a.metodoEntrada === 'FACIAL' || a.metodoSalida === 'FACIAL'));
            const chk = tr.querySelector('.as-chk');
            const est = tr.querySelector('.as-est');
            const ent = tr.querySelector('.as-ent');
            const sal = tr.querySelector('.as-sal');
            if (!previa && !tr.dataset.facial) return;
            tr.querySelector('.as-facial').classList.toggle('hidden', !previa);
            chk.checked = !previa;
            est.value = previa ? previa.estado : 'PRESENTE';
            ent.disabled = sal.disabled = false;
            ent.value = previa ? (previa.horaEntrada || '').slice(0, 5) : '08:00';
            sal.value = previa ? (previa.horaSalida || '').slice(0, 5) : '17:00';
            tr.dataset.facial = previa ? '1' : '';
            hayFaciales = hayFaciales || Boolean(previa);
        });
        document.getElementById('asAvisoFacial').classList.toggle('hidden', !hayFaciales);
    };
    document.getElementById('asObra').onchange = protegerMarcasFaciales;
    document.getElementById('asFecha').onchange = protegerMarcasFaciales;
    protegerMarcasFaciales();

    const facial = activarMarcacion({
        api, esc, hoyIso, empleados, asistencias, esVistaActual, mostrarAlerta,
        alMarcar: async () => {
            registradas = await api('/api/asistencias');
            pintarAsistencias();
            facial.refrescar(registradas);
            protegerMarcasFaciales();
        },
        irAManual: idObra => {
            const obra = document.getElementById('asObra');
            if (idObra) obra.value = String(idObra);
            document.getElementById('asFecha').value = hoyIso();
            protegerMarcasFaciales();
            document.getElementById('cardAsisManual').scrollIntoView({ block: 'start', behavior: 'smooth' });
            obra.focus({ preventScroll: true });
        }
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
            <div class="filtro-tabla"><label for="pdFiltroObra">Obra</label>
                <select id="pdFiltroObra">${obras.length > 1 ? '<option value="">Todas las obras</option>' : ''}${obras.map(o => `<option value="${o.idObra}">${esc(o.nombre)}</option>`).join('')}</select></div>
            <div class="table-wrap"><table>
                <thead><tr><th>ID</th><th>Trabajador</th><th>Partida</th><th>Fecha</th><th>Cantidad</th></tr></thead>
                <tbody id="tbProduccion"></tbody>
            </table></div>
        </div>`);

    const pintarProduccion = () => {
        const idObra = Number(document.getElementById('pdFiltroObra').value);
        const filtrada = lista.filter(p => !idObra || partMap.get(p.idPartida)?.idObra === idObra);
        montarHtmlSeguro(document.getElementById('tbProduccion'), filasOVacio(filtrada, p => {
            const emp = empMap.get(p.idEmpleado);
            const par = partMap.get(p.idPartida);
            const empTxt = emp ? emp.nombresApellidos : `#${p.idEmpleado}`;
            const parTxt = par ? (idObra ? par.nombre : `${par.obraNombre} — ${par.nombre}`) : `#${p.idPartida}`;
            const cantTxt = `${num(p.cantidadProducida)}${par?.unidadMedida ? ` ${esc(par.unidadMedida)}` : ''}`;
            return `<tr><td>${p.idProduccion}</td><td>${esc(empTxt)}</td><td>${esc(parTxt)}</td><td>${fecha(p.fecha)}</td><td>${cantTxt}</td></tr>`;
        }, 5, idObra ? 'Esta obra aún no tiene producción registrada.' : 'Aún no hay producción registrada.'));
    };
    document.getElementById('pdFiltroObra').onchange = pintarProduccion;
    pintarProduccion();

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
