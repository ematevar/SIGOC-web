const {test}=require('node:test');
const assert=require('node:assert/strict');
const fs=require('node:fs'),path=require('node:path');
const cargar=async()=>import('data:text/javascript;base64,'+Buffer.from(fs.readFileSync(path.join(__dirname,'../src/main/resources/static/js/capabilities/reportes/graficos.js'),'utf8')).toString('base64'));
test('Curva S separa obras, usa fechas ordenadas y mantiene porcentajes',async()=>{
 const {opcionesReporte}=(await cargar()).crearGraficos();
 const o=opcionesReporte('CURVA_S',{filas:[['A','2026-12-02',80,60],['A','2026-12-01',50,40],['B','2026-12-01',20,10]]});
 assert.deepEqual(o.xAxis.data,['2026-12-01','2026-12-02']);assert.equal(o.yAxis.max,100);
 assert.equal(o.series.length,4);assert.deepEqual(o.series[0].data,[50,80]);assert.deepEqual(o.series[1].data,[40,60]);
});
test('presupuesto desconocido no se grafica como cero',async()=>{
 const o=(await cargar()).crearGraficos().opcionesReporte('CONSUMO_MATERIALES',{filas:[['Cemento','bolsa','Sin presupuesto',20]]});
 assert.deepEqual(o.series[0].data,[null]);assert.deepEqual(o.series[1].data,[20]);
});
test('finanzas usa el egreso consolidado, no sólo material',async()=>{
 const o=(await cargar()).crearGraficos().opcionesReporte('FINANCIERO',{filas:[['Obra',1000,100,200,50,350,650,65]]});
 assert.deepEqual(o.series.map(s=>s.data[0]),[1000,350,650]);
});
test('cobranza grafica importes y no convierte la fecha ni el saldo en cobro',async()=>{
 const o=(await cargar()).crearGraficos().opcionesReporte('VALORIZACIONES_COBRANZAS',{filas:[['Obra','N1','Semana',50,1000,'CV01','PAGADA',700,'2026-12-07',300]]});
 assert.deepEqual(o.series.map(s=>s.data[0]),[1000,700]);
});
test('productividad conserva el promedio por asistencia',async()=>{
 const o=(await cargar()).crearGraficos().opcionesReporte('PERSONAL_PRODUCTIVIDAD',{filas:[['12345678','Trabajador','Operario',4,100,80,20]]});
 assert.deepEqual(o.series[0].data,[20]);
});
test('gráficos vacíos y catálogo cerrado',async()=>{
 const g=(await cargar()).crearGraficos();assert.equal(g.opcionesReporte('CURVA_S',{filas:[]}),null);
 assert.equal(g.opcionesReporte('DESCONOCIDO',{filas:[[1]]}),null);
});
