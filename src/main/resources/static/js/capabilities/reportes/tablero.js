import {montarHtmlSeguro} from '../../core/dom-seguro.js?v=fase3';
import {montarGrafico} from './motor-graficos.js?v=fase3';

const soles = valor => valor == null ? 'No estimable' : new Intl.NumberFormat('es-PE',{style:'currency',currency:'PEN',maximumFractionDigits:2}).format(valor);
const indice = valor => valor == null ? 'Sin base' : Number(valor).toFixed(2);
const tooltip = {confine:true,renderMode:'richText'};

export function opcionesSalud(nombre, valor) {
    return {tooltip,series:[{type:'gauge',min:0,max:2,startAngle:200,endAngle:-20,splitNumber:4,
        axisLine:{lineStyle:{width:12,color:[[0.5,'#b91c1c'],[0.6,'#b45309'],[1,'#15803d']]}},
        pointer:{length:'65%',width:4},axisTick:{show:false},splitLine:{length:10,lineStyle:{color:'#64748b'}},
        axisLabel:{distance:18,fontSize:11,color:'#334155'},title:{offsetCenter:[0,'65%'],fontSize:13},
        detail:{offsetCenter:[0,'35%'],fontSize:24,formatter:()=>indice(valor)},
        data:valor==null?[]:[{value:Math.min(2,Math.max(0,valor)),name:nombre}]}]};
}
export function opcionesValorGanado(obras) {
    const fechas=[...new Set(obras.flatMap(o=>o.curva.map(p=>p.fecha)))].sort((a,b)=>String(a).localeCompare(String(b)));
    const acumulado = (campo,fecha) => obras.reduce((s,o)=>s+Number(o.curva.filter(p=>p.fecha<=fecha).at(-1)?.[campo]??0),0);
    return {tooltip:{...tooltip,trigger:'axis'},legend:{data:['PV','EV','AC'],top:0},
        grid:{left:14,right:20,top:45,bottom:85,containLabel:true},
        xAxis:{type:'category',data:fechas,boundaryGap:false},yAxis:{type:'value',name:'Soles',axisLabel:{formatter:v=>new Intl.NumberFormat('es-PE',{notation:'compact'}).format(v)}},
        dataZoom:[{type:'inside'},{type:'slider',height:22,bottom:12}],
        series:['pv','ev','ac'].map((campo,i)=>({name:campo.toUpperCase(),type:'line',showSymbol:false,
            lineStyle:{width:2,type:i===0?'dashed':'solid'},itemStyle:{color:['#64748b','#1d4ed8','#b45309'][i]},
            data:fechas.map(fecha=>acumulado(campo,fecha))}))};
}
export function opcionesPartidas(obras) {
    const puntos=obras.flatMap(o=>o.partidas.filter(p=>p.indicadores.spi!=null&&p.indicadores.cpi!=null).map(p=>({
        name:`${o.nombre} · ${p.nombre}${p.indicadores.provisional?' (provisional)':''}`,
        value:[p.indicadores.spi,p.indicadores.cpi,p.peso],
        itemStyle:{color:p.critica?'#b91c1c':'#1d4ed8'}})));
    return {tooltip,grid:{left:16,right:30,top:35,bottom:55,containLabel:true},
        xAxis:{type:'value',name:'SPI',nameLocation:'middle',nameGap:30,min:0,max:Math.ceil(Math.max(1.2,...puntos.map(p=>p.value[0]*1.1))*10)/10},yAxis:{type:'value',name:'CPI',min:0,max:Math.ceil(Math.max(1.2,...puntos.map(p=>p.value[1]*1.1))*10)/10},
        series:[{type:'scatter',data:puntos,symbolSize:v=>Math.max(10,Math.min(54,Math.sqrt(v[2])*6)),
            markLine:{silent:true,symbol:'none',label:{show:true},data:[{xAxis:1},{yAxis:1}]}}]};
}
export function opcionesCobertura(materiales) {
    const conocidos=materiales.filter(m=>m.diasCobertura!=null).slice(0,30);
    return {tooltip:{...tooltip,trigger:'axis'},grid:{left:12,right:40,top:28,bottom:25,containLabel:true},
        xAxis:{type:'value',name:'Días',max:Math.max(6,...conocidos.map(m=>m.diasCobertura))},yAxis:{type:'category',inverse:true,data:conocidos.map(m=>m.nombre),axisLabel:{width:100,overflow:'truncate'}},
        series:[{type:'bar',data:conocidos.map(m=>({value:m.diasCobertura,itemStyle:{color:m.diasCobertura<5?'#b91c1c':'#1d4ed8'}})),
            markLine:{silent:true,symbol:'none',data:[{xAxis:5,name:'Alerta: 5 días'}]}}]};
}

export async function montarTableroGerencial({api,contenedor,esc,hoyIso,esVistaActual,alSalir,navegar}) {
    const obras=await api('/api/obras');
    if(!esVistaActual())return;
    montarHtmlSeguro(contenedor, `<section class="card control-heading"><div><h2>Tablero Gerencial</h2><p>Plazo, costo y abastecimiento de obra.</p></div>
        <form id="controlFiltro" class="control-filtro"><div><label for="controlObra">Obra</label><select id="controlObra"><option value="">Todas las obras</option>${obras.map(o=>`<option value="${o.idObra}">${esc(o.nombre)}</option>`).join('')}</select></div>
        <div><label for="controlCorte">Fecha de corte</label><input type="date" id="controlCorte" value="${hoyIso()}" max="${hoyIso()}" required></div><button class="btn btn-primary" type="submit">Actualizar</button></form></section>
        <div id="controlEstado" role="status"></div><div id="controlDatos"></div>`);
    const buscar=id=>contenedor.querySelector(`#${id}`);
    let revision=0, limpiezas=[];
    const limpiar=()=>{limpiezas.forEach(fn=>fn());limpiezas=[];};
    alSalir(limpiar);
    async function cargar() {
        const actual=++revision;
        const destino=buscar('controlDatos'), estado=buscar('controlEstado');
        const parametros=new URLSearchParams({fechaCorte:buscar('controlCorte').value});
        const idObra=buscar('controlObra').value;if(idObra)parametros.set('idObra',idObra);
        estado.textContent='Calculando indicadores…';destino.setAttribute('aria-busy','true');
        try {
            const datos=await api(`/api/reportes/tablero?${parametros}`);
            if(!esVistaActual()||actual!==revision)return;
            limpiar();
            if(!datos.obras.length){destino.textContent='No hay obras para este filtro. Registra obras y partidas para comenzar el control.';estado.textContent='';return;}
            const global=datos.global;
            const sinImputar=datos.obras.reduce((s,o)=>s+Number(o.costosSinImputar),0);
            const impacto=Math.max(0,...datos.obras.map(o=>o.diasImpactoCritico));
            montarHtmlSeguro(destino, `<section class="control-salud" aria-label="Salud del costo y plazo">
                <article class="card"><h3>Costo · CPI</h3><div id="controlCpi" class="control-gauge" role="img" aria-label="CPI ${esc(indice(global.cpi))}"></div><p>${global.cpi==null?'Aún no hay costos o avance suficientes.':'EV / AC · Menor que 1 indica costo superior al valor ganado.'}</p></article>
                <article class="card"><h3>Plazo · SPI</h3><div id="controlSpi" class="control-gauge" role="img" aria-label="SPI ${esc(indice(global.spi))}"></div><p>${global.spi==null?'No hay valor planificado a este corte.':'EV / PV · Menor que 1 indica avance inferior al plan.'}</p></article>
                <article class="card"><h3>Proyección al cierre</h3><dl class="control-metricas"><dt>Costo estimado · EAC</dt><dd>${soles(global.eac)}</dd>
                <dt>Sobrecosto proyectado</dt><dd>${global.variacionTermino==null?'No estimable':soles(Math.max(0,-global.variacionTermino))}</dd>
                <dt>Atraso estimado por SPI</dt><dd>${global.diasAtraso==null?'No estimable':`${global.diasAtraso} días`}</dd><dt>Impacto de partidas críticas</dt><dd>${impacto} días</dd></dl></article></section>
                <div class="control-calidad" role="note">Carga social: ${Number(datos.factorCargaSocial).toFixed(2)} × planilla base. Sin imputar: <strong>${soles(sinImputar)}</strong>.
                ${sinImputar>0?'El CPI por partida es provisional hasta completar la imputación.':''}
                ${global.provisional?'Planificación incompleta: faltan fechas o pesos para interpretar los indicadores.':''}</div>
                <section class="card"><h3>Riesgo de atraso y anomalías (IA) <span class="badge badge-info">Modelo orientativo</span></h3><p>El riesgo de atraso usa un modelo entrenado con datos sintéticos. Son señales para revisar en obra, no un diagnóstico.</p><button type="button" class="btn btn-secondary btn-sm" id="controlAnalizar">Actualizar análisis</button><div id="controlAlertas" aria-live="polite"></div></section>
                <section class="card"><h3>Valor ganado acumulado</h3><p>PV: planificado · EV: ganado · AC: egresos reales con carga social. Importes en soles.</p><div id="controlEvm" class="control-chart" role="img" aria-label="Curvas de PV, EV y AC acumulados"></div></section>
                <div class="control-doble"><section class="card"><h3>Partidas: plazo frente a costo</h3><p>Cada burbuja representa una partida; el tamaño indica su peso. Las críticas se identifican en rojo.</p><div id="controlPartidas" class="control-chart" role="img" aria-label="SPI frente a CPI por partida"></div>
                <p>${datos.obras.flatMap(o=>o.partidas).filter(p=>p.indicadores.cpi==null||p.indicadores.spi==null).length} partidas sin base suficiente para ubicar en el cuadrante.</p></section>
                <section class="card"><h3>Cobertura de stock</h3><p>Stock actual al ${esc(datos.fechaAbastecimiento)}. Promedio de los últimos 7 días; alerta inferior a 5 días.</p><div id="controlCobertura" class="control-chart" role="img" aria-label="Días de cobertura por material"></div>
                <p>Sin consumo reciente: ${datos.materiales.filter(m=>m.diasCobertura==null).length} materiales. Se muestran los 30 de menor cobertura conocida.</p></section></div>
                <section class="card control-compra"><div><h3>Compras requeridas hoy</h3><p>Demanda pendiente de partidas en ejecución o con inicio en los próximos 14 días, descontando stock global.</p></div>
                <div><strong>${soles(datos.comprasRequeridasHoy)}</strong><p>Inversión sugerida para revisión; no genera una compra.</p></div></section>
                <section class="card"><h3>Necesidades de materiales</h3><div class="table-wrap"><table><thead><tr><th>Material</th><th>Stock</th><th>Consumo / día</th><th>Cobertura</th><th>Pendiente</th><th>Comprar</th><th>Costo (S/)</th></tr></thead><tbody>${datos.materiales.map(m=>`<tr><td>${esc(m.nombre)} (${esc(m.unidad)})</td><td>${esc(m.stock)}</td><td>${Number(m.promedioDiario).toFixed(2)}</td><td>${m.diasCobertura==null?'Sin consumo reciente':`${m.diasCobertura} días`}</td><td>${esc(m.demandaPendiente)}</td><td>${esc(m.cantidadComprar)}</td><td>${soles(m.costoCompra)}</td></tr>`).join('')}</tbody></table></div></section>
                <details class="card control-detalle"><summary>Ver indicadores por partida</summary><p>El CPI de una partida es provisional mientras queden egresos de su obra sin imputar.</p>
                <div class="table-wrap"><table><thead><tr><th>Obra / partida</th><th>PV</th><th>EV</th><th>AC</th><th>SPI</th><th>CPI</th><th>EAC</th><th>Variación al término</th><th>Atraso por SPI</th></tr></thead><tbody>${datos.obras.flatMap(o=>o.partidas.map(p=>`<tr><td>${esc(o.nombre)} · ${esc(p.nombre)}${p.critica?' · Crítica':''}${p.indicadores.provisional?' · Provisional':''}</td><td>${soles(p.indicadores.pv)}</td><td>${soles(p.indicadores.ev)}</td><td>${soles(p.indicadores.ac)}</td><td>${indice(p.indicadores.spi)}</td><td>${indice(p.indicadores.cpi)}</td><td>${soles(p.indicadores.eac)}</td><td>${soles(p.indicadores.variacionTermino)}</td><td>${p.indicadores.diasAtraso==null?'No estimable':`${p.indicadores.diasAtraso} días`}</td></tr>`)).join('')}</tbody></table></div></details>
                <section class="card"><h3>Control por obra</h3><div class="table-wrap"><table><thead><tr><th>Obra</th><th>PV</th><th>EV</th><th>AC</th><th>Sin imputar</th><th>Fin proyectado por criticidad</th><th>Cronograma</th></tr></thead><tbody id="controlObrasFilas"></tbody></table></div></section>`);
            // Mantener los valores como texto: ningún tooltip inserta HTML del servidor.
            const tablaObras=buscar('controlObrasFilas');
            montarHtmlSeguro(tablaObras,datos.obras.map(o=>`<tr><td>${esc(o.nombre)}</td><td>${soles(o.indicadores.pv)}</td><td>${soles(o.indicadores.ev)}</td><td>${soles(o.indicadores.ac)}</td><td>${soles(o.costosSinImputar)}</td><td>${esc(o.finProyectado)} (+${o.diasImpactoCritico} días)</td><td><button type="button" class="btn btn-secondary btn-sm" data-gantt="${o.idObra}">Ver Gantt</button></td></tr>`).join(''));
            destino.querySelectorAll('[data-gantt]').forEach(b=>b.onclick=()=>navegar('AVANCES',{idObra:Number(b.dataset.gantt)}));
            const crear=(id,opciones)=>{const montado=montarGrafico(buscar(id),opciones);limpiezas.push(montado.limpiar);};
            crear('controlCpi',opcionesSalud('CPI',global.cpi));crear('controlSpi',opcionesSalud('SPI',global.spi));
            crear('controlEvm',opcionesValorGanado(datos.obras));crear('controlPartidas',opcionesPartidas(datos.obras));crear('controlCobertura',opcionesCobertura(datos.materiales));
            estado.textContent=`Corte ${datos.fechaCorte}. ${datos.obras.length} obras consultadas.`;
            const analizar=async()=>{
                const boton=buscar('controlAnalizar');
                boton.disabled=true;buscar('controlAlertas').textContent='Consultando analítica…';
                const resultados=await Promise.allSettled(['RIESGO_ATRASO','ANOMALIAS'].map(tipo=>api(`/api/reportes-inteligentes?tipo=${tipo}`)));
                if(!esVistaActual()||actual!==revision)return;
                montarHtmlSeguro(buscar('controlAlertas'),resultados.map((r,i)=>{
                    if(r.status==='rejected')return `<h4>${i?'Anomalías':'Riesgo de atraso'}</h4><p>Servicio no disponible. Puedes reintentar sin perder los indicadores.</p>`;
                    const rep=r.value.reporte;
                    return `<h4>${esc(rep.titulo)}</h4><p>${esc(r.value.notas?.join(' ')||'')}</p><p>${rep.filas.length} casos para revisar.</p><div class="table-wrap"><table><thead><tr>${rep.columnas.map(c=>`<th>${esc(c)}</th>`).join('')}</tr></thead><tbody>${rep.filas.slice(0,5).map(f=>`<tr>${f.map(c=>`<td>${esc(c)}</td>`).join('')}</tr>`).join('')}</tbody></table></div>`;
                }).join(''));
                boton.disabled=false;
            };
            buscar('controlAnalizar').onclick=analizar;
            // Sin await: el tablero queda usable mientras responden los modelos.
            analizar().catch(console.error);
        } catch(error) {
            if(!esVistaActual()||actual!==revision)return;
            limpiar();destino.replaceChildren();
            estado.textContent=`No se pudo calcular el tablero: ${error.message}. Usa Actualizar para reintentar.`;
        } finally {if(esVistaActual()&&actual===revision)destino.removeAttribute('aria-busy');}
    }
    buscar('controlFiltro').onsubmit=e=>{e.preventDefault();return cargar();};
    await cargar();
}
