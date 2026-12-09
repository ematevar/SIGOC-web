import {montarHtmlSeguro} from '../../core/dom-seguro.js?v=fase3';
import {enlazarSaldos} from './saldos.js?v=fase3';
import {crearMovimientos} from './movimientos.js?v=fase3';
import {crearPlanilla} from './planilla.js?v=fase3';
/** Vista de la capacidad con dependencias explicitas y revision de navegacion. */
export function crearVistaFinanzas({api,moduleContainer,esVistaActual=()=>true,esc,hoyIso,mostrarAlerta,sesion}){
const movimientos=crearMovimientos({api,esc,hoyIso,mostrarAlerta,puedeImputar:sesion.rol==='CONTADOR'});
const planilla=crearPlanilla({api,esc,hoyIso,mostrarAlerta});
async function renderFinanzas() {
    const [obras, ingresos, egresos, cierres] = await Promise.all([
        api('/api/obras'), api('/api/finanzas/ingresos'), api('/api/finanzas/egresos'), api('/api/finanzas/planillas')
    ]);
    const obrasOpt = obras.filter(o => o.operable).map(o => `<option value="${o.idObra}">${esc(o.nombre)}</option>`).join('');

    if(!esVistaActual())return;
    montarHtmlSeguro(moduleContainer, `
        <div class="tabs">
            <button class="btn btn-primary btn-sm" data-ftab="ing">Ingresos (RF-13)</button>
            <button class="btn btn-secondary btn-sm" data-ftab="pla">Cierre de Planilla (RF-14)</button>
            <button class="btn btn-secondary btn-sm" data-ftab="egr">Egresos (RF-15)</button>
        </div>

${movimientos.htmlIngresos(obrasOpt,ingresos,obras)}
${planilla.htmlPlanilla(obrasOpt,cierres,obras)}
${movimientos.htmlEgresos(obrasOpt,egresos,obras)}
`);

    enlazarSaldos(ingresos,egresos);
    document.querySelectorAll('[data-ftab]').forEach(btn => btn.onclick = () => {
        ['ing', 'pla', 'egr'].forEach(k => document.getElementById(`ftab-${k}`).classList.toggle('hidden', k !== btn.dataset.ftab));
        document.querySelectorAll('[data-ftab]').forEach(b => b.className = b === btn ? 'btn btn-primary btn-sm' : 'btn btn-secondary btn-sm');
    });

    movimientos.enlazarIngresos(renderFinanzas);
    planilla.enlazarPlanilla(renderFinanzas);
    movimientos.enlazarEgresos(renderFinanzas);

}
return {FINANZAS:renderFinanzas};
}
