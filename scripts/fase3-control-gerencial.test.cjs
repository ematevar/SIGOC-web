const {test}=require('node:test');
const assert=require('node:assert/strict');
const fs=require('node:fs'),path=require('node:path');
const fuente=fs.readFileSync(path.join(__dirname,'../src/main/resources/static/js/capabilities/reportes/tablero.js'),'utf8').replace(/^import .*;\r?\n/gm,'');
const modulo=import('data:text/javascript;base64,'+Buffer.from(fuente).toString('base64'));
test('gauges conservan valor real en texto aunque el dial esté acotado',async()=>{
 const {opcionesSalud}=await modulo;const g=opcionesSalud('CPI',3.25);
 assert.equal(g.series[0].data[0].value,2);assert.equal(g.series[0].detail.formatter(),'3.25');
 assert.deepEqual(opcionesSalud('CPI',null).series[0].data,[]);assert.equal(g.tooltip.confine,true);
});
test('cuadrante omite índices sin base y mantiene líneas 1.0 visibles',async()=>{
 const {opcionesPartidas}=await modulo;const o=opcionesPartidas([{nombre:'Obra',partidas:[{nombre:'A',peso:50,critica:true,indicadores:{spi:.5,cpi:.4,provisional:true}},{nombre:'B',peso:50,indicadores:{spi:null,cpi:1}}]}]);
 assert.equal(o.series[0].data.length,1);assert.equal(o.xAxis.max,1.2);assert.deepEqual(o.series[0].markLine.data,[{xAxis:1},{yAxis:1}]);
});
test('cobertura no convierte la ausencia de consumo en cero días',async()=>{
 const {opcionesCobertura}=await modulo;const o=opcionesCobertura([{nombre:'A',diasCobertura:2},{nombre:'Sin dato',diasCobertura:null}]);
 assert.deepEqual(o.yAxis.data,['A']);assert.equal(o.xAxis.max,6);assert.equal(o.series[0].markLine.data[0].xAxis,5);
});
test('valor ganado conserva las tres series monetarias y zoom temporal',async()=>{
 const {opcionesValorGanado}=await modulo;const o=opcionesValorGanado([{curva:[{fecha:'2026-12-01',pv:100,ev:80,ac:90},{fecha:'2026-12-02',pv:200,ev:160,ac:180}]}]);
 assert.deepEqual(o.series.map(s=>s.name),['PV','EV','AC']);assert.deepEqual(o.series[2].data,[90,180]);assert.equal(o.dataZoom.length,2);assert.equal(o.tooltip.confine,true);
});
