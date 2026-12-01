export function crearMovimientos({api,esc,hoyIso,mostrarAlerta}){
 function htmlIngresos(obrasOpt,ingresos){return `        <div id="ftab-ing">
            <div class="card">
                <h3>Registrar Ingreso de Obra</h3>
                <form id="formIngreso" class="form-grid">
                    <div class="form-group"><label>Obra</label><select id="inObra">${obrasOpt}</select></div>
                    <div class="form-group"><label>Fecha *</label><input id="inFecha" type="date" value="${hoyIso()}" required></div>
                    <div class="form-group"><label>Concepto *</label><input id="inConcepto" maxlength="150" required></div>
                    <div class="form-group"><label>Monto (S/) *</label><input id="inMonto" type="number" step="0.01" min="0.01" required></div>
                    <div class="form-group"><button type="submit" class="btn btn-primary">Registrar Ingreso</button></div>
                </form>
                <div id="inSaldoInfo" class="alert alert-info" data-saldo-obra="inObra"></div>
            </div>
            <div class="card">
                <h3>Ingresos Activos</h3>
                <div class="table-wrap"><table>
                    <thead><tr><th>ID</th><th>Obra</th><th>Fecha</th><th>Concepto</th><th>Monto (S/)</th></tr></thead>
                    <tbody>${ingresos.map(i => `<tr><td>${i.idIngreso}</td><td>#${i.idObra}</td><td>${esc(i.fecha)}</td><td>${esc(i.concepto)}</td><td>S/ ${Number(i.monto).toFixed(2)}</td></tr>`).join('')}</tbody>
                </table></div>
            </div>
        </div>

`;}
 function enlazarIngresos(renderFinanzas){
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


}
 function htmlEgresos(obrasOpt,egresos){return `        <div id="ftab-egr" class="hidden">
            <div class="card">
                <h3>Registrar Egreso Directo ("Otro")</h3>
                <form id="formEgreso" class="form-grid">
                    <div class="form-group"><label>Obra</label><select id="egObra">${obrasOpt}</select></div>
                    <div class="form-group"><label>Fecha *</label><input id="egFecha" type="date" value="${hoyIso()}" required></div>
                    <div class="form-group"><label>Concepto *</label><input id="egConcepto" maxlength="150" required></div>
                    <div class="form-group"><label>Monto (S/) *</label><input id="egMonto" type="number" step="0.01" min="0.01" required></div>
                    <div class="form-group"><button type="submit" class="btn btn-primary">Registrar Egreso</button></div>
                </form>
                <div id="egSaldoInfo" class="alert alert-info" data-saldo-obra="egObra"></div>
            </div>
            <div class="card">
                <h3>Historial de Egresos</h3>
                <div class="table-wrap"><table>
                    <thead><tr><th>ID</th><th>Obra</th><th>Fecha</th><th>Tipo</th><th>Concepto</th><th>Monto (S/)</th></tr></thead>
                    <tbody>${egresos.map(e => `<tr><td>${e.idEgreso}</td><td>#${e.idObra}</td><td>${esc(e.fecha)}</td><td><span class="badge badge-info">${esc(e.tipoEgreso)}</span></td><td>${esc(e.concepto)}</td><td>S/ ${Number(e.monto).toFixed(2)}</td></tr>`).join('')}</tbody>
                </table></div>
            </div>
        </div>`;}
 function enlazarEgresos(renderFinanzas){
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
 return {htmlIngresos,enlazarIngresos,htmlEgresos,enlazarEgresos};
}
