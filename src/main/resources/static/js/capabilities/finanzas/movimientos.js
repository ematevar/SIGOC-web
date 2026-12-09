import {soles,fecha,filasOVacio,recortado} from '../../core/formato.js?v=fase4';
export function crearMovimientos({api,esc,hoyIso,mostrarAlerta,puedeImputar=false}){
 const nombreObra=(obras,id)=>{const o=(obras||[]).find(x=>x.idObra===id);return o?recortado(o.nombre,esc):`#${id}`;};
 function htmlIngresos(obrasOpt,ingresos,obras){return `        <div id="ftab-ing">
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
                    <tbody>${filasOVacio(ingresos, i => `<tr><td>${i.idIngreso}</td><td>${nombreObra(obras,i.idObra)}</td><td>${fecha(i.fecha)}</td><td>${esc(i.concepto)}</td><td>${soles(i.monto)}</td></tr>`, 5, 'Aún no hay ingresos registrados.')}</tbody>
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
 function htmlEgresos(obrasOpt,egresos,obras){return `        <div id="ftab-egr" class="hidden">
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
                    <thead><tr><th>ID</th><th>Obra</th><th>Fecha</th><th>Tipo</th><th>Concepto</th><th>Monto (S/)</th><th>Partida</th></tr></thead>
                    <tbody>${filasOVacio(egresos, e => `<tr><td>${e.idEgreso}</td><td>${nombreObra(obras,e.idObra)}</td><td>${fecha(e.fecha)}</td><td><span class="badge badge-info">${esc(e.tipoEgreso)}</span></td><td>${esc(e.concepto)}</td><td>${soles(e.monto)}</td><td>${e.idPartida?'#'+e.idPartida:'Sin imputar'}</td></tr>`, 7, 'Aún no hay egresos registrados.')}</tbody>
                </table></div>
            </div>
            ${puedeImputar?`<div class="card"><h3>Imputar costo a una partida</h3><p>Asigna el egreso completo sin cambiar su importe ni generar otro movimiento.</p>
            <form id="formImputacion" class="form-grid"><div class="form-group"><label for="imEgreso">Egreso</label><select id="imEgreso">${egresos.map(e=>`<option value="${e.idEgreso}" data-obra="${e.idObra}" data-partida="${e.idPartida??''}">#${e.idEgreso} · ${esc(e.concepto)} · S/ ${Number(e.monto).toFixed(2)}</option>`).join('')}</select></div>
            <div class="form-group"><label for="imPartida">Partida de la misma obra</label><select id="imPartida"><option value="">Sin imputar</option></select></div><button type="submit" class="btn btn-primary">Guardar imputación</button></form><p id="imEstado" role="status"></p></div>`:''}
        </div>`;}
 function enlazarEgresos(renderFinanzas){
    const imEgreso=document.getElementById('imEgreso');
    if(imEgreso) {
        let revision=0;
        const cargar=async()=>{
            const actual=++revision;
            const obra=imEgreso.selectedOptions[0]?.dataset.obra;
            const select=document.getElementById('imPartida');
            const guardar=document.querySelector('#formImputacion button');
            select.disabled=true;guardar.disabled=true;
            select.replaceChildren(new Option('Cargando partidas…',''));
            try {
                const listado=obra?await api(`/api/partidas?idObra=${obra}`):[];
                if(actual!==revision||!imEgreso.isConnected)return;
                select.replaceChildren(new Option('Sin imputar',''),...listado.map(p=>new Option(p.nombre,String(p.idPartida))));
                select.value=imEgreso.selectedOptions[0]?.dataset.partida||'';
                select.disabled=false;guardar.disabled=!imEgreso.value;
                document.getElementById('imEstado').textContent='';
            } catch(error) {
                if(actual===revision&&imEgreso.isConnected)document.getElementById('imEstado').textContent='No se pudieron cargar las partidas. Vuelve a seleccionar el egreso para reintentar.';
            }
        };
        imEgreso.onchange=()=>cargar().catch(e=>mostrarAlerta(e.message,'error'));
        cargar().catch(e=>mostrarAlerta(e.message,'error'));
        document.getElementById('formImputacion').onsubmit=async e=>{
            e.preventDefault();
            if(!imEgreso.value||document.getElementById('imPartida').disabled)return;
            try {
                const id=document.getElementById('imPartida').value;
                await api(`/api/finanzas/egresos/${imEgreso.value}/partida`,{method:'PUT',body:{idPartida:id?Number(id):null}});
                mostrarAlerta('Imputación guardada y auditada.');await renderFinanzas();
            } catch(error){mostrarAlerta(error.message,'error');}
        };
    }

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
