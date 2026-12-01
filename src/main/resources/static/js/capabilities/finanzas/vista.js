/** Vista de la capacidad con dependencias explicitas; una instancia por shell. */
export function crearVistaFinanzas({api,moduleContainer,esc,hoyIso,mostrarAlerta}){
async function renderFinanzas() {
    const [obras, ingresos, egresos, cierres] = await Promise.all([
        api('/api/obras'), api('/api/finanzas/ingresos'), api('/api/finanzas/egresos'), api('/api/finanzas/planillas')
    ]);
    const obrasOpt = obras.filter(o => o.operable).map(o => `<option value="${o.idObra}">${esc(o.nombre)}</option>`).join('');

    moduleContainer.innerHTML = `
        <div class="tabs">
            <button class="btn btn-primary btn-sm" data-ftab="ing">Ingresos (RF-13)</button>
            <button class="btn btn-secondary btn-sm" data-ftab="pla">Cierre de Planilla (RF-14)</button>
            <button class="btn btn-secondary btn-sm" data-ftab="egr">Egresos (RF-15)</button>
        </div>

        <div id="ftab-ing">
            <div class="card">
                <h3>Registrar Ingreso de Obra</h3>
                <form id="formIngreso" class="form-grid">
                    <div class="form-group"><label>Obra</label><select id="inObra">${obrasOpt}</select></div>
                    <div class="form-group"><label>Fecha *</label><input id="inFecha" type="date" value="${hoyIso()}" required></div>
                    <div class="form-group"><label>Concepto *</label><input id="inConcepto" maxlength="150" required></div>
                    <div class="form-group"><label>Monto (S/) *</label><input id="inMonto" type="number" step="0.01" min="0.01" required></div>
                    <div class="form-group"><button type="submit" class="btn btn-primary">Registrar Ingreso</button></div>
                </form>
            </div>
            <div class="card">
                <h3>Ingresos Activos</h3>
                <div class="table-wrap"><table>
                    <thead><tr><th>ID</th><th>Obra</th><th>Fecha</th><th>Concepto</th><th>Monto (S/)</th></tr></thead>
                    <tbody>${ingresos.map(i => `<tr><td>${i.idIngreso}</td><td>#${i.idObra}</td><td>${esc(i.fecha)}</td><td>${esc(i.concepto)}</td><td>S/ ${Number(i.monto).toFixed(2)}</td></tr>`).join('')}</tbody>
                </table></div>
            </div>
        </div>

        <div id="ftab-pla" class="hidden">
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
                <div id="planillaPreviewBox" class="hidden" style="margin-top:14px;"></div>
            </div>
            <div class="card">
                <h3>Cierres de Planilla Registrados</h3>
                <div class="table-wrap"><table>
                    <thead><tr><th>ID</th><th>Obra</th><th>Periodo</th><th>Fecha Cierre</th><th>Monto Total (S/)</th></tr></thead>
                    <tbody>${cierres.map(c => `<tr><td>${c.idCierre}</td><td>#${c.idObra}</td><td>${esc(c.fechaInicioPeriodo)} → ${esc(c.fechaFinPeriodo)}</td><td>${esc(c.fechaCierre)}</td><td><strong>S/ ${Number(c.montoTotal).toFixed(2)}</strong></td></tr>`).join('')}</tbody>
                </table></div>
            </div>
        </div>

        <div id="ftab-egr" class="hidden">
            <div class="card">
                <h3>Registrar Egreso Directo ("Otro")</h3>
                <form id="formEgreso" class="form-grid">
                    <div class="form-group"><label>Obra</label><select id="egObra">${obrasOpt}</select></div>
                    <div class="form-group"><label>Fecha *</label><input id="egFecha" type="date" value="${hoyIso()}" required></div>
                    <div class="form-group"><label>Concepto *</label><input id="egConcepto" maxlength="150" required></div>
                    <div class="form-group"><label>Monto (S/) *</label><input id="egMonto" type="number" step="0.01" min="0.01" required></div>
                    <div class="form-group"><button type="submit" class="btn btn-primary">Registrar Egreso</button></div>
                </form>
            </div>
            <div class="card">
                <h3>Historial de Egresos</h3>
                <div class="table-wrap"><table>
                    <thead><tr><th>ID</th><th>Obra</th><th>Fecha</th><th>Tipo</th><th>Concepto</th><th>Monto (S/)</th></tr></thead>
                    <tbody>${egresos.map(e => `<tr><td>${e.idEgreso}</td><td>#${e.idObra}</td><td>${esc(e.fecha)}</td><td><span class="badge badge-info">${esc(e.tipoEgreso)}</span></td><td>${esc(e.concepto)}</td><td>S/ ${Number(e.monto).toFixed(2)}</td></tr>`).join('')}</tbody>
                </table></div>
            </div>
        </div>`;

    document.querySelectorAll('[data-ftab]').forEach(btn => btn.onclick = () => {
        ['ing', 'pla', 'egr'].forEach(k => document.getElementById(`ftab-${k}`).classList.toggle('hidden', k !== btn.dataset.ftab));
        document.querySelectorAll('[data-ftab]').forEach(b => b.className = b === btn ? 'btn btn-primary btn-sm' : 'btn btn-secondary btn-sm');
    });

    document.getElementById('formIngreso').onsubmit = async (e) => {
        e.preventDefault();
        try {
            await api('/api/finanzas/ingresos', {
                method: 'POST',
                body: {
                    idObra: Number(document.getElementById('inObra').value),
                    fecha: document.getElementById('inFecha').value,
                    concepto: document.getElementById('inConcepto').value.trim(),
                    monto: Number(document.getElementById('inMonto').value)
                }
            });
            mostrarAlerta('Ingreso registrado.');
            await renderFinanzas();
        } catch (err) { mostrarAlerta(err.message, 'error'); }
    };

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
            box.innerHTML = `
                <div class="alert alert-info">Previsualización de planilla — Total estimado: <strong>S/ ${Number(prev.totalPlanilla).toFixed(2)}</strong></div>
                <div class="table-wrap"><table>
                    <thead><tr><th>Trabajador</th><th>DNI</th><th>Cargo</th><th>Días Válidos</th><th>Jornal (S/)</th><th>Subtotal (S/)</th></tr></thead>
                    <tbody>${prev.trabajadores.map(t => `<tr><td>${esc(t.nombresApellidos)}</td><td>${esc(t.dni)}</td><td>${esc(t.cargo)}</td><td>${t.diasValidos}</td><td>S/ ${Number(t.jornalDiario).toFixed(2)}</td><td><strong>S/ ${Number(t.subtotal).toFixed(2)}</strong></td></tr>`).join('')}</tbody>
                </table></div>`;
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

    document.getElementById('formEgreso').onsubmit = async (e) => {
        e.preventDefault();
        try {
            await api('/api/finanzas/egresos', {
                method: 'POST',
                body: {
                    idObra: Number(document.getElementById('egObra').value),
                    fecha: document.getElementById('egFecha').value,
                    concepto: document.getElementById('egConcepto').value.trim(),
                    monto: Number(document.getElementById('egMonto').value)
                }
            });
            mostrarAlerta('Egreso registrado.');
            await renderFinanzas();
        } catch (err) { mostrarAlerta(err.message, 'error'); }
    };
}
return {FINANZAS:renderFinanzas};
}
