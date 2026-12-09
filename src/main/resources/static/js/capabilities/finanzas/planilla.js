import {montarHtmlSeguro} from '../../core/dom-seguro.js?v=fase3';
import {soles,fecha,filasOVacio,recortado} from '../../core/formato.js?v=fase3';
export function crearPlanilla({api,esc,hoyIso,mostrarAlerta}){
 function htmlPlanilla(obrasOpt,cierres,obras){
 const nombreObra=id=>{const o=(obras||[]).find(x=>x.idObra===id);return o?recortado(o.nombre,esc):`Obra ${id}`;};
 return `        <div id="ftab-pla" class="hidden">
            <div class="card">
                <h3>Cerrar e Inmovilizar Planilla de Asistencias (RF-14)</h3>
                <form id="formCierre" class="form-grid">
                    <div class="form-group"><label>Obra</label><select id="clObra">${obrasOpt}</select></div>
                    <div class="form-group"><label>Desde *</label><input id="clDesde" type="date" required></div>
                    <div class="form-group"><label>Hasta *</label><input id="clHasta" type="date" value="${hoyIso()}" required></div>
                    <div class="form-group" style="display:flex;gap:8px;align-items:flex-end;">
                        <button type="button" id="btnPreviewPlanilla" class="btn btn-secondary">Previsualizar</button>
                        <button type="submit" class="btn btn-warning">Cerrar Planilla</button>
                    </div>
                </form>
                <div id="clSaldoInfo" class="alert alert-info" data-saldo-obra="clObra"></div>
                <div id="planillaPreviewBox" class="hidden" style="margin-top:14px;"></div>
            </div>
            <div class="card">
                <h3>Cierres de Planilla Registrados</h3>
                <div class="table-wrap"><table>
                    <thead><tr><th>ID</th><th>Obra</th><th>Periodo</th><th>Fecha Cierre</th><th>Monto Total (S/)</th></tr></thead>
                    <tbody>${filasOVacio(cierres, c => `<tr><td>${c.idCierre}</td><td>${nombreObra(c.idObra)}</td><td>${fecha(c.fechaInicioPeriodo)} → ${fecha(c.fechaFinPeriodo)}</td><td>${fecha(c.fechaCierre)}</td><td><strong>${soles(c.montoTotal)}</strong></td></tr>`, 5, 'Aún no hay cierres de planilla.')}</tbody>
                </table></div>
            </div>
        </div>

`;}
 function enlazarPlanilla(renderFinanzas){
    document.getElementById('btnPreviewPlanilla').onclick = async () => {
        const idObra = document.getElementById('clObra').value;
        const desde = document.getElementById('clDesde').value;
        const hasta = document.getElementById('clHasta').value;
        if (!idObra || !desde || !hasta) {
            mostrarAlerta('Selecciona obra, fecha inicio y fecha fin para previsualizar.', 'warning');
            return;
        }
        try {
            const prev = await api(`/api/finanzas/planillas/preview?idObra=${idObra}&desde=${desde}&hasta=${hasta}`);
            const box = document.getElementById('planillaPreviewBox');
            box.classList.remove('hidden');
            montarHtmlSeguro(box, `
                <div class="alert alert-info">Previsualización de planilla — Total estimado: <strong>S/ ${Number(prev.totalPlanilla).toFixed(2)}</strong></div>
                <div class="table-wrap"><table>
                    <thead><tr><th>Trabajador</th><th>DNI</th><th>Cargo</th><th>Días Válidos</th><th>Jornal (S/)</th><th>Subtotal (S/)</th></tr></thead>
                    <tbody>${prev.trabajadores.map(t => `<tr><td>${esc(t.nombresApellidos)}</td><td>${esc(t.dni)}</td><td>${esc(t.cargo)}</td><td>${t.diasValidos}</td><td>S/ ${Number(t.jornalDiario).toFixed(2)}</td><td><strong>S/ ${Number(t.subtotal).toFixed(2)}</strong></td></tr>`).join('')}</tbody>
                </table></div>`);
        } catch (err) { mostrarAlerta(err.message, 'error'); }
    };

    document.getElementById('formCierre').onsubmit = async (e) => {
        e.preventDefault();
        if (!confirm('El cierre de planilla es inmutable y genera los egresos automáticamente. ¿Continuar?')) return;
        try {
            const c = await api('/api/finanzas/planillas/cerrar', {
                method: 'POST',
                body: {
                    idObra: Number(document.getElementById('clObra').value),
                    desde: document.getElementById('clDesde').value,
                    hasta: document.getElementById('clHasta').value
                }
            });
            mostrarAlerta(`Planilla cerrada (#${c.idCierre}) por S/ ${Number(c.montoTotal).toFixed(2)}`);
            await renderFinanzas();
        } catch (err) { mostrarAlerta(err.message, 'error'); }
    };


}
 return {htmlPlanilla,enlazarPlanilla};
}
