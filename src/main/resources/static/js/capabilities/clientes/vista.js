import {montarHtmlSeguro} from '../../core/dom-seguro.js?v=fase3';
/** Vista de la capacidad con dependencias explicitas y revision de navegacion. */
export function crearVistaClientes({api,sesion,moduleContainer,esVistaActual=()=>true,esc,mostrarAlerta}){
async function renderClientes() {
    const clientes = await api('/api/clientes');
    const esAdmin = sesion.rol === 'GERENTE';
    let editId = null;

    if(!esVistaActual())return;
    montarHtmlSeguro(moduleContainer, `
        ${esAdmin ? `
        <div class="card">
            <h3 id="clTitulo">Registrar Cliente / Contratante</h3>
            <form id="formCliente" class="form-grid">
                <div class="form-group"><label>Tipo Documento *</label>
                    <select id="clTipo">
                        <option value="RUC">RUC (11 dígitos SUNAT)</option>
                        <option value="DNI">DNI (8 dígitos)</option>
                    </select>
                </div>
                <div class="form-group"><label>Número Documento *</label>
                    <input id="clDoc" maxlength="11" minlength="11" inputmode="numeric" required placeholder="11 dígitos (RUC)">
                </div>
                <div class="form-group"><label>Nombre Completo / Razón Social *</label><input id="clNombre" maxlength="150" required></div>
                <div class="form-group"><label>Teléfono (7–9 dígitos) *</label>
                    <input id="clTel" maxlength="9" minlength="7" inputmode="numeric" required placeholder="952123456">
                </div>
                <div class="form-group"><label>Correo</label><input id="clCorreo" type="email" maxlength="120"></div>
                <div class="form-group"><label>Dirección</label><input id="clDir" maxlength="200"></div>
                <div class="form-group" style="display:flex;gap:8px;">
                    <button type="submit" class="btn btn-primary">Guardar</button>
                    <button type="button" id="btnClLimpiar" class="btn btn-secondary">Limpiar</button>
                </div>
            </form>
        </div>` : '<div class="alert alert-info">Vista de consulta (solo el Gerente crea, edita o elimina clientes).</div>'}
        <div class="card">
            <h3>Clientes Activos</h3>
            <div class="table-wrap"><table>
                <thead><tr><th>ID</th><th>Tipo</th><th>Documento</th><th>Nombre / Razón Social</th><th>Teléfono</th><th>Correo</th>${esAdmin ? '<th>Acciones</th>' : ''}</tr></thead>
                <tbody id="tbClientes"></tbody>
            </table></div>
        </div>`);

    montarHtmlSeguro(document.getElementById('tbClientes'), clientes.map(c => `
        <tr>
            <td>${c.idCliente}</td>
            <td><span class="badge badge-info">${esc(c.tipoDocumento)}</span></td>
            <td>${esc(c.numeroDocumento)}</td>
            <td>${esc(c.nombreRazonSocial)}</td>
            <td>${esc(c.telefono)}</td>
            <td>${esc(c.correo || '-')}</td>
            ${esAdmin ? `<td>
                <button class="btn btn-secondary btn-sm" data-editc="${c.idCliente}">Editar</button>
                <button class="btn btn-danger btn-sm" data-delc="${c.idCliente}">Eliminar</button>
            </td>` : ''}
        </tr>`).join(''));

    if (!esAdmin) return;

    const clDoc = document.getElementById('clDoc');
    const clTel = document.getElementById('clTel');
    const clTipo = document.getElementById('clTipo');
    aplicarSoloDigitos(clDoc);
    aplicarSoloDigitos(clTel);

    function ajustarDoc(limpiarValor) {
        if (limpiarValor) clDoc.value = '';
        if (clTipo.value === 'DNI') {
            clDoc.minLength = 8;
            clDoc.maxLength = 8;
            clDoc.placeholder = '8 dígitos (DNI)';
        } else {
            clDoc.maxLength = 11;
            clDoc.minLength = 11;
            clDoc.placeholder = '11 dígitos (RUC SUNAT)';
        }
    }
    clTipo.onchange = () => ajustarDoc(true);

    document.getElementById('btnClLimpiar').onclick = () => {
        editId = null;
        document.getElementById('clTitulo').textContent = 'Registrar Cliente / Contratante';
        document.getElementById('formCliente').reset();
        ajustarDoc(true);
    };

    document.querySelectorAll('[data-editc]').forEach(b => b.onclick = () => {
        const c = clientes.find(x => x.idCliente == b.dataset.editc);
        if (!c) return;
        editId = c.idCliente;
        document.getElementById('clTitulo').textContent = `Editar Cliente #${editId}`;
        clTipo.value = c.tipoDocumento;
        ajustarDoc(false);
        clDoc.value = c.numeroDocumento;
        document.getElementById('clNombre').value = c.nombreRazonSocial;
        clTel.value = c.telefono;
        document.getElementById('clCorreo').value = c.correo || '';
        document.getElementById('clDir').value = c.direccion || '';
    });

    document.querySelectorAll('[data-delc]').forEach(b => b.onclick = async () => {
        if (!confirm('¿Eliminar cliente?')) return;
        try {
            await api(`/api/clientes/${b.dataset.delc}`, { method: 'DELETE' });
            mostrarAlerta('Cliente eliminado.');
            await renderClientes();
        } catch (err) { mostrarAlerta(err.message, 'error'); }
    });

    document.getElementById('formCliente').onsubmit = async (e) => {
        e.preventDefault();
        try {
            const payload = {
                tipoDocumento: clTipo.value,
                numeroDocumento: clDoc.value.trim(),
                nombreRazonSocial: document.getElementById('clNombre').value.trim(),
                telefono: clTel.value.trim(),
                correo: document.getElementById('clCorreo').value.trim(),
                direccion: document.getElementById('clDir').value.trim()
            };
            if (editId) {
                await api(`/api/clientes/${editId}`, { method: 'PUT', body: payload });
                mostrarAlerta('Cliente actualizado.');
            } else {
                await api('/api/clientes', { method: 'POST', body: payload });
                mostrarAlerta('Cliente registrado.');
            }
            await renderClientes();
        } catch (err) { mostrarAlerta(err.message, 'error'); }
    };
}
function aplicarSoloDigitos(el) {
    el.addEventListener('input', () => {
        el.value = el.value.replace(/[^0-9]/g, '');
    });
}
return {CLIENTES:renderClientes};
}
