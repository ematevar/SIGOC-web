/** Opciones ECharts puras: los reportes conservan sus tablas y exportaciones. */
const numero = valor => typeof valor === 'number' && Number.isFinite(valor) ? valor : null;
const base = {animation:false, tooltip:{trigger:'axis',confine:true,renderMode:'richText'},
    legend:{type:'scroll',bottom:0},grid:{left:16,right:20,top:30,bottom:75,containLabel:true}};
export function crearGraficos() {
    function opcionesReporte(tipo, reporte) {
        const filas = reporte.filas ?? [];
        if (!filas.length) return null;
        if (tipo === 'CURVA_S') {
            const fechas=[...new Set(filas.map(f=>String(f[1])))].sort((a,b)=>a.localeCompare(b));
            const obras=[...new Set(filas.map(f=>String(f[0])))];
            return {...base,xAxis:{type:'category',data:fechas},yAxis:{type:'value',name:'Avance (%)',max:100},
                series:obras.flatMap(obra=>[2,3].map((col,i)=>({name:obra+' · '+(i?'Ejecutado':'Planificado'),type:'line',showSymbol:false,
                    data:fechas.map(fecha=>numero(filas.find(f=>String(f[0])===obra&&String(f[1])===fecha)?.[col]))})))};
        }
        const catalogo={CONSUMO_MATERIALES:{nombre:0,series:[['Presupuestado',2],['Consumido',3]],unidad:'Cantidad'},
            PERSONAL_PRODUCTIVIDAD:{nombre:1,series:[['Productividad',6]],unidad:'Producción / asistencia'},
            FINANCIERO:{nombre:0,series:[['Ingresos',1],['Egresos',5],['Saldo',6]],unidad:'Soles'},
            VALORIZACIONES_COBRANZAS:{nombre:0,series:[['Valorizado',4],['Cobrado',7]],unidad:'Soles'}};
        const config=catalogo[tipo]; if(!config)return null;
        return {...base,xAxis:{type:'category',data:filas.map(f=>String(f[config.nombre])),axisLabel:{width:90,overflow:'truncate'}},
            yAxis:{type:'value',name:config.unidad},series:config.series.map(([name,col])=>({name,type:'bar',data:filas.map(f=>numero(f[col]))}))};
    }
    return {opcionesReporte};
}
