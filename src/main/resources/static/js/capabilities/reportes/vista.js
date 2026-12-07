import {montarHtmlSeguro} from '../../core/dom-seguro.js?v=fase3';
import {crearGraficos} from './graficos.js?v=fase3';
import {montarReportesInteligentes} from './inteligentes.js?v=fase3';
import {montarGrafico} from './motor-graficos.js?v=fase3';
/** Vista de la capacidad con dependencias explicitas y revision de navegacion. */
export function crearVistaReportes({api,moduleContainer,esVistaActual=()=>true,esc,mostrarAlerta,alSalir=()=>{}}){
const {opcionesReporte}=crearGraficos();
async function renderReportes() {
    const obras = await api('/api/obras');
    if(!esVistaActual())return;
    montarHtmlSeguro(moduleContainer, `
        <div class="card">
            <h3>Reportes Gerenciales (RF-16 / RF-22)</h3>
            <form id="formRep" class="form-grid">
                <div class="form-group"><label>Tipo de Reporte</label>
                    <select id="rpTipo">
                        <option value="CURVA_S">Curva S — Avance Planificado vs Ejecutado</option>
                        <option value="CONSUMO_MATERIALES">Consumo de Materiales Real vs Presupuestado</option>
                        <option value="PERSONAL_PRODUCTIVIDAD">Personal — Asistencia y Productividad</option>
                        <option value="FINANCIERO">Estado Financiero y Rentabilidad</option>
                        <option value="VALORIZACIONES_COBRANZAS">Valorizaciones, Comprobantes y Cobranzas (RF-22)</option>
                    </select>
                </div>
                <div class="form-group"><label>Obra (opcional)</label>
                    <select id="rpObra"><option value="">Todas las obras</option>${obras.map(o => `<option value="${o.idObra}">${esc(o.nombre)}</option>`).join('')}</select>
                </div>
                <div class="form-group"><label>Desde</label><input id="rpDesde" type="date"></div>
                <div class="form-group"><label>Hasta</label><input id="rpHasta" type="date"></div>
                <div class="form-group" style="display:flex;gap:6px;flex-wrap:wrap;">
                    <button type="submit" class="btn btn-primary">Generar</button>
                    <button type="button" class="btn btn-secondary" data-exp="PDF">PDF</button>
                    <button type="button" class="btn btn-success" data-exp="XLSX">Excel</button>
                    <button type="button" class="btn btn-secondary" data-exp="CSV">CSV</button>
                </div>
            </form>
        </div>
        <div id="rpChartCard" class="card">
            <h3 id="rpChartTitulo">Gráfico del Reporte</h3>
            <div id="rpChart" class="control-chart" role="img" aria-label="Gráfico del reporte"></div>
        </div>
        <div class="card">
            <h3 id="rpTitulo">Resultado del Reporte</h3>
            <div class="table-wrap"><table id="rpTabla"></table></div>
        </div>
        <div class="card">
            <h3>Reportes inteligentes</h3>
            <div class="form-grid">
                <div class="form-group"><label for="riTipo">Análisis</label>
                    <select id="riTipo">
                        <option value="RIESGO_ATRASO">Riesgo de atraso por obra</option>
                        <option value="ABASTECIMIENTO">Abastecimiento y compra sugerida</option>
                        <option value="ANOMALIAS">Anomalías de compras y consumos</option>
                        <option value="FLUJO_CAJA">Flujo de caja proyectado</option>
                        <option value="PERSONAL">Personal: casos a verificar</option>
                    </select>
                </div>
                <div class="form-group" style="display:flex;gap:6px;flex-wrap:wrap;">
                    <button type="button" id="riGenerar" class="btn btn-primary">Analizar</button>
                    <button type="button" id="riPDF" class="btn btn-secondary">PDF</button>
                    <button type="button" id="riXLSX" class="btn btn-success">Excel</button>
                    <button type="button" id="riCSV" class="btn btn-secondary">CSV</button>
                </div>
            </div>
            <p id="riEstado" role="status"></p>
            <ul id="riNotas"></ul>
            <div class="table-wrap"><table id="riTabla"></table></div>
        </div>`);

    function queryParams() {
        const p = new URLSearchParams({ tipo: document.getElementById('rpTipo').value });
        const ob = document.getElementById('rpObra').value;
        const d = document.getElementById('rpDesde').value;
        const h = document.getElementById('rpHasta').value;
        if (ob) p.set('idObra', ob);
        if (d) p.set('desde', d);
        if (h) p.set('hasta', h);
        return p;
    }

    let limpiarGrafico=()=>{};
    alSalir(()=>limpiarGrafico());
    let revisionReporte=0;
    async function cargarReporte() {
        const revision=++revisionReporte;
        const p = queryParams();
        const tipo = document.getElementById('rpTipo').value;
        const rep = await api(`/api/reportes?${p.toString()}`);
        if(!esVistaActual()||revision!==revisionReporte)return;
        document.getElementById('rpTitulo').textContent = rep.titulo;
        document.getElementById('rpChartTitulo').textContent = `Visualización — ${rep.titulo}`;
        limpiarGrafico();
        const grafico=document.getElementById('rpChart');grafico.replaceChildren();
        const opciones=opcionesReporte(tipo,rep);
        if(opciones)limpiarGrafico=montarGrafico(grafico,opciones).limpiar;
        else grafico.textContent='Sin datos para graficar.';
        const thead = `<thead><tr>${rep.columnas.map(c => `<th>${esc(c)}</th>`).join('')}</tr></thead>`;
        const tbody = `<tbody>${rep.filas.map(f => `<tr>${f.map(c => `<td>${esc(c)}</td>`).join('')}</tr>`).join('')}</tbody>`;
        montarHtmlSeguro(document.getElementById('rpTabla'), thead + tbody);
    }

    document.getElementById('formRep').onsubmit = async (e) => {
        e.preventDefault();
        try { await cargarReporte(); } catch (err) { mostrarAlerta(err.message, 'error'); }
    };
    document.querySelectorAll('[data-exp]').forEach(b => b.onclick = () => {
        const p = queryParams();
        p.set('formato', b.dataset.exp);
        window.location.href = `/api/reportes/exportar?${p.toString()}`;
    });
    montarReportesInteligentes({api, documento: document, mostrarAlerta,
        descargar: url => { window.location.href = url; }});
    await cargarReporte();
}



return {REPORTES:renderReportes};
}
