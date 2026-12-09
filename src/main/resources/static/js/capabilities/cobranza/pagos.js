import {montarHtmlSeguro} from '../../core/dom-seguro.js?v=fase3';
import {num,soles,filasOVacio} from '../../core/formato.js?v=fase3';
/** Vista de la capacidad con dependencias explicitas y revision de navegacion. */
export function crearVistaPagos({api,sesion,moduleContainer,esVistaActual=()=>true,mostrarAlerta}){
async function renderPagos() {
    const [obras, valorizaciones, comprobantes, pagos, tipoCambio] = await Promise.all([
        api('/api/obras'), api('/api/valorizaciones'), api('/api/valorizaciones/comprobantes'),
        api('/api/pagos'), api('/api/tipo-cambio')
    ]);
    const valsNoPagadas = valorizaciones.filter(v => v.estado !== 'PAGADA');
    const compsEmitidos = comprobantes.filter(c => c.estado === 'EMITIDO');
    const esFinanzas = sesion.rol === 'CONTADOR';
    const obraMap = new Map(obras.map(o => [o.idObra, o]));
    const nombreObra = id => obraMap.get(id)?.nombre ?? `Obra ${id}`;
    const compMap = new Map(comprobantes.map(c => [c.idComprobante, c]));

    if(!esVistaActual())return;
    montarHtmlSeguro(moduleContainer, `
        <div class="card">
            <h3>Tipo de Cambio Referencial USD → PEN (PayPal Sandbox)</h3>
            <form id="formTc" class="form-grid">
                <div class="form-group"><label for="tcPar">Par de Moneda</label><input id="tcPar" value="USD → PEN" disabled></div>
                <div class="form-group"><label for="tcValor">Valor (S/ por 1 USD) *</label>
                    <input id="tcValor" type="number" step="0.0001" min="0.1" required>
                </div>
                <div class="form-group"><label for="tcFecha">Última actualización</label>
                    <input id="tcFecha" disabled>
                </div>
                <div id="tcBotonContenedor" class="form-group"></div>
            </form>
        </div>
        <div class="card">
            <h3>Registro / Conciliación Interna de Pagos (Genera Ingreso Automático)</h3>
            <form id="formPago" class="form-grid">
                <div class="form-group"><label for="pgObra">Obra Destino *</label>
                    <select id="pgObra"></select>
                </div>
                <div class="form-group"><label for="pgVal">Valorización (Opcional)</label>
                    <select id="pgVal"><option value="">-- Ninguna --</option></select>
                </div>
                <div class="form-group"><label for="pgComp">Comprobante CV01 (Opcional)</label>
                    <select id="pgComp"><option value="">-- Ninguno --</option></select>
                </div>
                <div class="form-group"><label for="pgMonto">Monto (S/) *</label><input id="pgMonto" type="number" step="0.01" min="0.01" required></div>
                <div class="form-group"><label for="pgMetodo">Método</label>
                    <select id="pgMetodo">
                        <option value="TARJETA_SIMULADA">Tarjeta Simulada</option>
                        <option value="TRANSFERENCIA_SIMULADA">Transferencia Simulada</option>
                        <option value="PAYPAL_SANDBOX">PayPal Sandbox</option>
                    </select>
                </div>
                <div class="form-group"><label for="pgCodigo">Cód. Operación (Opcional)</label><input id="pgCodigo" placeholder="Autogenerado si vacío"></div>
                <div class="form-group"><button type="submit" class="btn btn-success">Aprobar y Registrar Pago</button></div>
            </form>
        </div>
        <div class="card">
            <h3>Historial de Pagos y Auditoría de Pasarela</h3>
            <div class="table-wrap"><table>
                <thead><tr><th>ID</th><th>Obra</th><th>Comprob.</th><th>Ingreso</th><th>Pasarela / Método</th><th>Cód. Operación</th><th>Monto (S/)</th><th>Cobro</th><th>Tarjeta</th><th>Estado</th></tr></thead>
                <tbody id="tablaPagosBody"></tbody>
            </table></div>
        </div>`);

    const tcValorInput = document.getElementById('tcValor');
    tcValorInput.value = Number(tipoCambio.valor || 3.75).toFixed(4);
    if (!esFinanzas) tcValorInput.disabled = true;

    const tcFechaInput = document.getElementById('tcFecha');
    tcFechaInput.value = tipoCambio.fechaActualizacion
        ? String(tipoCambio.fechaActualizacion).replace('T', ' ').slice(0, 16)
        : '-';

    if (esFinanzas) {
        const btnTc = document.createElement('button');
        btnTc.type = 'submit';
        btnTc.className = 'btn btn-secondary';
        btnTc.textContent = 'Actualizar Tipo de Cambio';
        document.getElementById('tcBotonContenedor').appendChild(btnTc);
    }

    const selObra = document.getElementById('pgObra');
    obras.filter(o => o.operable).forEach(o => {
        const opt = document.createElement('option');
        opt.value = o.idObra;
        opt.textContent = o.nombre;
        selObra.appendChild(opt);
    });

    const selVal = document.getElementById('pgVal');
    valsNoPagadas.forEach(v => {
        const opt = document.createElement('option');
        opt.value = v.idValorizacion;
        opt.textContent = `N° ${v.numero || v.idValorizacion} · ${nombreObra(v.idObra)} · ${v.periodo} (${soles(v.montoValorizado)})`;
        selVal.appendChild(opt);
    });

    const selComp = document.getElementById('pgComp');
    compsEmitidos.forEach(c => {
        const opt = document.createElement('option');
        opt.value = c.idComprobante;
        opt.textContent = `${c.serieNumero} (${soles(c.total)})`;
        selComp.appendChild(opt);
    });

    const tbody = document.getElementById('tablaPagosBody');
    if (pagos.length === 0) montarHtmlSeguro(tbody, filasOVacio([], () => '', 10, 'Aún no hay pagos registrados.'));
    pagos.forEach(p => {
        const tr = document.createElement('tr');

        const tdId = document.createElement('td');
        tdId.textContent = String(p.idPago);

        const tdObra = document.createElement('td');
        const nombre = nombreObra(p.idObra);
        tdObra.textContent = nombre.length > 28 ? `${nombre.slice(0, 27)}…` : nombre;
        tdObra.title = nombre;

        const tdComp = document.createElement('td');
        tdComp.textContent = p.idComprobante ? (compMap.get(p.idComprobante)?.serieNumero ?? `N° ${p.idComprobante}`) : '-';

        const tdIng = document.createElement('td');
        tdIng.textContent = p.idIngresoGenerado ? `#${p.idIngresoGenerado}` : '-';

        const tdMetodo = document.createElement('td');
        tdMetodo.textContent = `${p.pasarela || '-'} / ${p.metodoPago || ''}`;

        const tdCod = document.createElement('td');
        const strongCod = document.createElement('strong');
        strongCod.textContent = String(p.codigoOperacion || '');
        tdCod.appendChild(strongCod);

        const tdMonto = document.createElement('td');
        tdMonto.textContent = soles(p.monto);

        const tdCobro = document.createElement('td');
        tdCobro.textContent = p.montoCobro ? `${num(p.montoCobro)} ${p.monedaCobro || 'PEN'}` : '-';

        const tdTarj = document.createElement('td');
        tdTarj.textContent = p.ultimos4 ? `${p.marcaTarjeta || ''} *${p.ultimos4}` : '-';

        const tdEstado = document.createElement('td');
        if (p.motivo) tdEstado.title = p.motivo;
        const spEstado = document.createElement('span');
        spEstado.className = `badge ${p.estado === 'APROBADO' ? 'badge-ok' : 'badge-danger'}`;
        spEstado.textContent = String(p.estado || '');
        tdEstado.appendChild(spEstado);

        tr.append(tdId, tdObra, tdComp, tdIng, tdMetodo, tdCod, tdMonto, tdCobro, tdTarj, tdEstado);
        tbody.appendChild(tr);
    });

    if (esFinanzas) {
        document.getElementById('formTc').onsubmit = async (e) => {
            e.preventDefault();
            try {
                await api('/api/tipo-cambio', {
                    method: 'PUT',
                    body: { valor: Number(document.getElementById('tcValor').value) }
                });
                mostrarAlerta('Tipo de cambio USD/PEN actualizado.');
                await renderPagos();
            } catch (err) { mostrarAlerta(err.message, 'error'); }
        };
    }

    document.getElementById('pgVal').onchange = (e) => {
        const v = valsNoPagadas.find(x => x.idValorizacion == e.target.value);
        if (v) {
            document.getElementById('pgObra').value = v.idObra;
            document.getElementById('pgMonto').value = v.montoValorizado;
        }
    };

    document.getElementById('pgComp').onchange = (e) => {
        const c = compsEmitidos.find(x => x.idComprobante == e.target.value);
        if (c) {
            const v = valorizaciones.find(x => x.idValorizacion == c.idValorizacion);
            if (v) {
                document.getElementById('pgObra').value = v.idObra;
                document.getElementById('pgVal').value = v.idValorizacion;
            }
            document.getElementById('pgMonto').value = c.total;
        }
    };

    document.getElementById('formPago').onsubmit = async (e) => {
        e.preventDefault();
        const idVal = document.getElementById('pgVal').value;
        const idComp = document.getElementById('pgComp').value;
        try {
            const p = await api('/api/pagos', {
                method: 'POST',
                body: {
                    idObra: Number(document.getElementById('pgObra').value),
                    idValorizacion: idVal ? Number(idVal) : null,
                    idComprobante: idComp ? Number(idComp) : null,
                    monto: Number(document.getElementById('pgMonto').value),
                    metodoPago: document.getElementById('pgMetodo').value,
                    codigoOperacion: document.getElementById('pgCodigo').value.trim() || null
                }
            });
            mostrarAlerta(`Pago aprobado (${p.codigoOperacion}). Ingreso automático #${p.idIngresoGenerado} creado.`);
            await renderPagos();
        } catch (err) { mostrarAlerta(err.message, 'error'); }
    };
}

// Cambio de contraseña y cierre de sesión
return {PAGOS:renderPagos};
}
