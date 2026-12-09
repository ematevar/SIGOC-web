import {montarHtmlSeguro} from '../../core/dom-seguro.js?v=fase3';
import {soles,fecha,filasOVacio,recortado} from '../../core/formato.js?v=fase3';
/** Vista de la capacidad con dependencias explicitas y revision de navegacion. */
export function crearVistaValorizaciones({api,sesion,moduleContainer,esVistaActual=()=>true,esc,hoyIso,mostrarAlerta}){
async function renderValorizaciones() {
    const [obras, valorizaciones, comprobantes] = await Promise.all([
        api('/api/obras'), api('/api/valorizaciones'), api('/api/valorizaciones/comprobantes')
    ]);
    const esAdmin = sesion.rol === 'CONTADOR';
    const puedeValorizar = esAdmin || sesion.rol === 'RESIDENTE';
    const pendientes = valorizaciones.filter(v => v.estado === 'PENDIENTE');
    const inicioMes = hoyIso().slice(0, 7) + '-01';
    const obraMap = new Map(obras.map(o => [o.idObra, o]));
    const nombreObra = id => obraMap.get(id)?.nombre ?? `Obra ${id}`;
    const valMap = new Map(valorizaciones.map(v => [v.idValorizacion, v]));

    if(!esVistaActual())return;
    montarHtmlSeguro(moduleContainer, `
        ${puedeValorizar ? `
        <div class="card">
            <h3>Registrar Valorización Automática de Obra (RN-20..RN-22)</h3>
            <form id="formVal" class="form-grid">
                <div class="form-group"><label>Obra *</label>
                    <select id="valObra">${obras.filter(o => o.operable).map(o => `<option value="${o.idObra}">${esc(o.nombre)}</option>`).join('')}</select>
                </div>
                <div class="form-group"><label>Periodo Inicio *</label><input id="valIni" type="date" value="${inicioMes}" required></div>
                <div class="form-group"><label>Periodo Fin *</label><input id="valFin" type="date" value="${hoyIso()}" required></div>
                <div class="form-group"><label>Fecha Emisión</label><input id="valFecha" type="date" value="${hoyIso()}" required></div>
                <div class="form-group" style="display:flex; gap:8px; align-items:flex-end;">
                    <button type="button" id="btnValPreview" class="btn btn-secondary">Previsualizar Cálculo</button>
                    <button type="submit" class="btn btn-primary">Registrar Valorización</button>
                </div>
            </form>
            <div id="valObraResumen" class="alert alert-info"></div>
            <div id="valPreviewBox" class="hidden" style="margin-top:12px; padding:12px; background:#f8fafc; border:1px solid #cbd5e1; border-radius:8px;"></div>
        </div>` : ''}
        ${esAdmin ? `
        <div class="card">
            <h3>Emitir Comprobante Interno de Valorización (CV01 · IGV 18% · Enlace 72h)</h3>
            <form id="formComp" class="form-grid">
                <div class="form-group"><label>Valorización Pendiente</label>
                    <select id="cmpVal">${pendientes.map(v => `<option value="${v.idValorizacion}">N° ${v.numero || 1} · ${esc(nombreObra(v.idObra))} · ${esc(v.periodo)} (${soles(v.montoValorizado)})</option>`).join('')}</select>
                </div>
                <div class="form-group"><label>Serie - Correlativo (Opcional)</label><input id="cmpSerie" placeholder="Autogenerado CV01-XXXXXX si vacío"></div>
                <div class="form-group"><button type="submit" class="btn btn-primary">Emitir Comprobante CV01</button></div>
            </form>
        </div>` : ''}
        <div class="card">
            <h3>Valorizaciones Registradas</h3>
            <div class="table-wrap"><table>
                <thead><tr><th>N°</th><th>Obra</th><th>Periodo</th><th>Emisión</th><th>% Periodo (Acum.)</th><th>Subtotal</th><th>IGV</th><th>Total (S/)</th><th>Estado</th></tr></thead>
                <tbody>${filasOVacio(valorizaciones, v => `<tr>
                    <td>N° ${v.numero || v.idValorizacion}</td><td>${recortado(nombreObra(v.idObra), esc)}</td><td>${esc(v.periodo)}</td><td>${fecha(v.fechaEmision)}</td>
                    <td>${Number(v.porcentajeAvancePeriodo).toFixed(2)}% (${Number(v.avanceAcumulado || 0).toFixed(2)}%)</td>
                    <td>${soles(v.subtotal || 0)}</td><td>${soles(v.igv || 0)}</td>
                    <td><strong>${soles(v.montoValorizado)}</strong></td>
                    <td><span class="badge ${v.estado === 'PAGADA' ? 'badge-ok' : v.estado === 'FACTURADA' ? 'badge-info' : 'badge-warn'}">${esc(v.estado)}</span></td>
                </tr>`, 9, 'Aún no hay valorizaciones registradas.')}</tbody>
            </table></div>
        </div>
        <div class="card">
            <h3>Comprobantes Internos CV01 y Enlaces de Pago (72h)</h3>
            <div class="table-wrap"><table>
                <thead><tr><th>Serie-Número</th><th>Valorización</th><th>Emisión</th><th>Subtotal</th><th>IGV</th><th>Total</th><th>Vigencia Enlace</th><th>Estado</th><th>Acciones</th></tr></thead>
                <tbody>${filasOVacio(comprobantes, c => `<tr>
                    <td><strong>${esc(c.serieNumero)}</strong></td><td>${valMap.has(c.idValorizacion) ? `N° ${valMap.get(c.idValorizacion).numero || c.idValorizacion} · ${recortado(nombreObra(valMap.get(c.idValorizacion).idObra), esc, 20)}` : `N° ${c.idValorizacion}`}</td><td>${fecha(c.fechaEmision)}</td>
                    <td>${soles(c.subtotal)}</td><td>${soles(c.igv)}</td><td>${soles(c.total)}</td>
                    <td>${c.venceEl ? `${fecha(c.venceEl)} ${esc(String(c.venceEl).slice(11, 16))}` : '-'}</td>
                    <td><span class="badge ${c.estado === 'PAGADO' ? 'badge-ok' : 'badge-info'}">${esc(c.estado)}</span></td>
                    <td style="white-space:nowrap;">
                        <a class="btn btn-secondary btn-sm" href="/api/valorizaciones/comprobantes/${c.idComprobante}/pdf" target="_blank">PDF</a>
                        ${c.codigoPago ? `<button type="button" class="btn btn-secondary btn-sm" data-copylink="${esc(c.codigoPago)}">Copiar Link</button>` : ''}
                        ${esAdmin && c.estado === 'EMITIDO' ? `<button type="button" class="btn btn-primary btn-sm" data-renlink="${c.idComprobante}">Renovar 72h</button>` : ''}
                    </td>
                </tr>`, 9, 'Aún no hay comprobantes emitidos.')}</tbody>
            </table></div>
        </div>`);

    document.querySelectorAll('[data-copylink]').forEach(b => b.onclick = async () => {
        const url = `${window.location.origin}/pago/${b.dataset.copylink}`;
        try {
            await navigator.clipboard.writeText(url);
            mostrarAlerta(`Enlace público copiado: ${url}`);
        } catch {
            window.prompt('Copia el enlace público de pago (72h):', url);
        }
    });

    if (esAdmin) {
        document.querySelectorAll('[data-renlink]').forEach(b => b.onclick = async () => {
            try {
                await api(`/api/valorizaciones/comprobantes/${b.dataset.renlink}/renovar-enlace`, { method: 'POST' });
                mostrarAlerta('Enlace de pago renovado por 72 horas adicionales.');
                await renderValorizaciones();
            } catch (err) { mostrarAlerta(err.message, 'error'); }
        });

        document.getElementById('formComp').onsubmit = async (e) => {
            e.preventDefault();
            const idVal = document.getElementById('cmpVal').value;
            if (!idVal) { mostrarAlerta('No hay valorizaciones pendientes por facturar.', 'warning'); return; }
            try {
                const c = await api(`/api/valorizaciones/${idVal}/comprobante`, {
                    method: 'POST',
                    body: {
                        tipoComprobante: 'COMPROBANTE_VALORIZACION',
                        serieNumero: document.getElementById('cmpSerie').value.trim() || null
                    }
                });
                mostrarAlerta(`Comprobante ${c.serieNumero} emitido (Total S/ ${Number(c.total).toFixed(2)}).`);
                await renderValorizaciones();
            } catch (err) { mostrarAlerta(err.message, 'error'); }
        };
    }

    if (!puedeValorizar) return;

    const valObraEl = document.getElementById('valObra');
    const valObraResumenEl = document.getElementById('valObraResumen');
    const actualizarResumenValObra = async () => {
        if (!valObraEl || !valObraResumenEl) return;
        const idObra = Number(valObraEl.value);
        if (!idObra) {
            valObraResumenEl.textContent = 'No hay obras operables disponibles.';
            return;
        }
        const valsObra = valorizaciones.filter(v => v.idObra === idObra);
        const totalVal = valsObra.reduce((s, v) => s + Number(v.montoValorizado || 0), 0);
        let avanceActual = 0;
        try {
            const pond = await api(`/api/avances/obra/${idObra}`);
            avanceActual = Number(pond.avanceAcumulado || 0);
        } catch {
            avanceActual = 0;
        }
        const detalleVals = valsObra.length > 0
            ? `${valsObra.length} emitida(s) · Total: S/ ${totalVal.toFixed(2)}`
            : '0 emitidas';
        valObraResumenEl.textContent = `Avance físico actual: ${avanceActual.toFixed(2)}% · Valorizaciones en esta obra: ${detalleVals}`;
    };
    valObraEl.onchange = actualizarResumenValObra;
    await actualizarResumenValObra();

    document.getElementById('btnValPreview').onclick = async () => {
        const box = document.getElementById('valPreviewBox');
        try {
            const p = await api(`/api/valorizaciones/preview?idObra=${document.getElementById('valObra').value}&periodoInicio=${document.getElementById('valIni').value}&periodoFin=${document.getElementById('valFin').value}`);
            montarHtmlSeguro(box, `
                <strong>Vista previa — Valorización N° ${p.numeroSiguiente} (${esc(p.nombreObra)})</strong><br>
                Avance físico acumulado a la fecha fin: <strong>${Number(p.avanceAcumulado).toFixed(2)}%</strong> ·
                Ya valorizado: <strong>${Number(p.avanceYaValorizado).toFixed(2)}%</strong> ·
                <strong>Avance del periodo: ${Number(p.porcentajeAvancePeriodo).toFixed(2)}%</strong><br>
                Subtotal: S/ ${Number(p.subtotal).toFixed(2)} · IGV (18%): S/ ${Number(p.igv).toFixed(2)} ·
                <strong>Total: S/ ${Number(p.total).toFixed(2)}</strong>`);
            box.classList.remove('hidden');
        } catch (err) {
            box.classList.add('hidden');
            mostrarAlerta(err.message, 'error');
        }
    };

    document.getElementById('formVal').onsubmit = async (e) => {
        e.preventDefault();
        try {
            await api('/api/valorizaciones', {
                method: 'POST',
                body: {
                    idObra: Number(document.getElementById('valObra').value),
                    periodoInicio: document.getElementById('valIni').value,
                    periodoFin: document.getElementById('valFin').value,
                    fechaEmision: document.getElementById('valFecha').value
                }
            });
            mostrarAlerta('Valorización automática registrada.');
            await renderValorizaciones();
        } catch (err) { mostrarAlerta(err.message, 'error'); }
    };
}
return {VALORIZACIONES:renderValorizaciones};
}
