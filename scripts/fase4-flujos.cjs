const assert=require('node:assert/strict');

// Identidades sinteticas de 16 bits que entiende MotorFacialSimuladoAdapter.
// ENROLADA y DUDOSA coinciden con las constantes de NavegadorFase3MySqlIT.
const ENROLADA=0x1234,DUDOSA=0x0D0D,DESCONOCIDA=0x7777;
const MINIMO_TACTIL=43.5; // 44 px con tolerancia de redondeo subpixel
// Solo el modal de enrolamiento: #modalClave comparte .modal-backdrop y permanece oculto en el DOM.
const MODAL_FACIAL='.modal-backdrop:has([data-cam])';

/**
 * Sustituye la camara por un lienzo que dibuja el mismo rostro sintetico de RostroSintetico.
 * La pose sigue el paso activo de la guia en pantalla y la identidad la elige la prueba.
 */
function camaraSintetica(identidadInicial){
 window.__f4Identidad=identidadInicial;
 navigator.mediaDevices.getUserMedia=async()=>{
  const lienzo=document.createElement('canvas');const g=lienzo.getContext('2d');
  const dibujar=()=>{
   const vista=document.querySelector('.modal-backdrop [data-cam-view]')||document.querySelector('[data-cam-view]');
   // Misma proporcion que la vista: el recorte central de la aplicacion no elimina nada.
   const proporcion=vista&&vista.clientHeight?vista.clientWidth/vista.clientHeight:4/3;
   const alto=proporcion>=1?360:480;const ancho=Math.round(alto*proporcion);
   if(lienzo.width!==ancho||lienzo.height!==alto){lienzo.width=ancho;lienzo.height=alto;}
   const paso=document.querySelector('[data-cam-pasos] li.is-actual')?.textContent||'';
   const escala=Math.min(ancho,alto)/320;const dx=(ancho-320*escala)/2,dy=(alto-320*escala)/2;
   // Desplazamiento cambiante: dos tomas nunca son una imagen estatica repetida.
   const vaiven=(Math.floor(performance.now()/90)%13)-6;
   const punto=(color,x,y)=>{g.fillStyle=color;g.beginPath();g.arc(dx+(x+vaiven)*escala,dy+y*escala,8*escala,0,2*Math.PI);g.fill();};
   g.fillStyle='rgb(200,200,200)';g.fillRect(0,0,ancho,alto);
   g.fillStyle='rgb(150,150,150)';g.beginPath();g.ellipse(dx+160*escala,dy+150*escala,80*escala,110*escala,0,0,2*Math.PI);g.fill();
   const narizX=160+(paso.includes('Izquierda')?24:paso.includes('Derecha')?-24:0);
   punto('#ff0000',130,120);punto('#00ff00',190,120);punto('#0000ff',narizX,paso.includes('Arriba')?148:165);
   punto('#ffff00',135,210);punto('#ff00ff',185,210);
   for(let bit=0;bit<16;bit++){
    g.fillStyle=window.__f4Identidad&(1<<bit)?'#000000':'#ffffff';
    g.fillRect(bit*ancho/16,alto*0.9,ancho/16+1,alto*0.1+1);
   }
  };
  dibujar();
  const flujo=lienzo.captureStream(30);const pista=flujo.getVideoTracks()[0];
  const reloj=setInterval(()=>{if(pista.readyState==='ended')clearInterval(reloj);else dibujar();},50);
  return flujo;
 };
}

module.exports=async({browser,base,escenario,nuevaPagina,login,navegar,listo})=>{
 const contextos=[];const estado={};let residente;
 const fecha=(dias=0)=>{const hoy=new Intl.DateTimeFormat('en-CA',{timeZone:'America/Lima',year:'numeric',month:'2-digit',day:'2-digit'}).format(new Date());const d=new Date(hoy+'T12:00:00Z');d.setUTCDate(d.getUTCDate()+dias);return d.toISOString().slice(0,10);};
 async function abrir(rol){
  const context=await browser.newContext({viewport:{width:1366,height:768}});contextos.push(context);
  await context.addInitScript(camaraSintetica,ENROLADA);
  const page=await nuevaPagina(context);await login(page,rol);await listo(page);return page;
 }
 async function api(page,url,method='GET',body){return page.evaluate(async({url,method,body})=>{
  const r=await fetch(url,{method,credentials:'same-origin',headers:{'Content-Type':'application/json','X-CSRF-TOKEN':document.body.dataset.csrf},...(body?{body:JSON.stringify(body)}:{})});
  const text=await r.text();return {status:r.status,body:text?JSON.parse(text):null};
 },{url,method,body});}
 /** Pulsa y espera la respuesta del comando; la secuencia de camara tarda unos diez segundos. */
 async function comando(page,selector,url,status){
  const desde=await page.evaluate(()=>window.__f3Respuestas.length);
  await page.locator(selector).click();
  const handle=await page.waitForFunction(({desde,url})=>window.__f3Respuestas.slice(desde).find(r=>r.url===url&&r.method==='POST'),{desde,url},{timeout:30000});
  const respuesta=await handle.jsonValue();await handle.dispose();await listo(page);
  assert.equal(respuesta.status,status,respuesta.texto);return JSON.parse(respuesta.texto);
 }
 const asistencia=async(idEmpleado,idObra)=>(await api(residente,'/api/asistencias')).body.filter(a=>a.idEmpleado===idEmpleado&&a.idObra===idObra&&a.fecha===fecha());
 async function irAsistencia(idObra,identidad,tipo='ENTRADA'){
  await navegar(residente,'Asistencia');await residente.locator('#fcObra').selectOption(String(idObra));
  await residente.locator(`input[name="fcTipo"][value="${tipo}"]`).check({force:true});
  await residente.evaluate(valor=>{window.__f4Identidad=valor;},identidad);
 }
 const textoCamara=raiz=>residente.locator(raiz+' [data-cam-estado]').innerText();

 async function comprobarSinDesborde(page){
  const medidas=await page.evaluate(()=>({
   pagina:document.documentElement.scrollWidth-document.documentElement.clientWidth,
   tablas:[...document.querySelectorAll('#moduleContainer .table-stack')].map(t=>t.scrollWidth-t.clientWidth)
  }));
  assert.ok(medidas.pagina<=0,'Desborde horizontal de la pagina: '+medidas.pagina+' px');
  assert.ok(medidas.tablas.every(x=>x<=1),'Desborde horizontal en tablas: '+medidas.tablas);
 }
 async function comprobarObjetivosTactiles(page,selector){
  const medidas=await page.locator(selector).evaluateAll(xs=>xs.filter(x=>x.getClientRects().length)
   .map(x=>({texto:x.textContent.trim().slice(0,40),alto:x.getBoundingClientRect().height,ancho:x.getBoundingClientRect().width})));
  assert.ok(medidas.length>0,'Sin elementos visibles para '+selector);
  assert.deepEqual(medidas.filter(m=>m.alto<MINIMO_TACTIL||m.ancho<MINIMO_TACTIL),[],'Objetivos menores de 44 px en '+selector);
 }
 async function comprobarTarjetas(page){
  const tablas=await page.locator('#moduleContainer .table-stack').evaluateAll(xs=>xs.map(t=>{
   const fila=t.querySelector('tbody tr'),celda=fila?.querySelector('td');
   return {cabecera:getComputedStyle(t.querySelector('thead')).display,
    fila:fila&&getComputedStyle(fila).display,celda:celda&&getComputedStyle(celda).display,
    etiqueta:celda&&getComputedStyle(celda,'::before').content,
    sinEtiqueta:[...t.querySelectorAll('tbody td')].filter(td=>!td.dataset.label).length};
  }));
  assert.ok(tablas.length>0);
  for(const t of tablas){
   assert.equal(t.cabecera,'none');assert.equal(t.sinEtiqueta,0);
   if(t.fila){assert.equal(t.fila,'block');assert.equal(t.celda,'flex');assert.notEqual(t.etiqueta,'none');}
  }
 }
 async function medirMarcacion(page){return page.evaluate(()=>{
  const caja=s=>{const r=document.querySelector(s).getBoundingClientRect();return {x:r.x,y:r.y,ancho:r.width,alto:r.height,derecha:r.right,abajo:r.bottom};};
  return {rem:parseFloat(getComputedStyle(document.documentElement).fontSize),panel:caja('#panelFacial'),resumen:caja('.facial-resumen'),camara:caja('#panelFacial .cam'),vista:caja('#panelFacial [data-cam-view]')};
 });}
 function comprobarDosColumnas(m){
  assert.ok(m.resumen.x>=m.panel.derecha-1,'El resumen debe estar al lado de la camara: '+JSON.stringify(m));
  assert.ok(Math.abs(m.resumen.y-m.panel.y)<=1,'Las dos columnas deben iniciar a la misma altura');
  assert.ok(m.camara.derecha<=m.panel.derecha+1&&m.camara.x>=m.panel.x-1,'La camara se sale de su panel');
 }

 try{
  await escenario('fase4_enrolamiento_facial_con_consentimiento',async()=>{
   const gerente=await abrir('gerente');
   for(const [clave,nombre]of [['obra','Obra Facial F4'],['obraDudosa','Obra Facial Dudosa F4'],['obraTerminal','Obra Terminal F4']]){
    const obra=await api(gerente,'/api/obras','POST',{nombre,cliente:'Cliente F4',ubicacion:'Lima',presupuestoTotal:100,fechaInicioPlan:fecha(-7),fechaFinPlan:fecha(30),estado:'En Ejecución'});
    assert.equal(obra.status,201,JSON.stringify(obra.body));estado[clave]=obra.body.idObra;
   }
   residente=await abrir('residente');
   for(const [clave,nombre,dni]of [['facial','Trabajador Facial','75678901'],['manual','Trabajador Respaldo','75678902']]){
    const empleado=await api(residente,'/api/empleados','POST',{nombresApellidos:nombre,dni,cargo:'Operario',jornalDiario:90,fechaIngreso:fecha(-10)});
    assert.equal(empleado.status,201,JSON.stringify(empleado.body));estado[clave]=empleado.body.idEmpleado;
   }
   await navegar(residente,'Personal');await residente.locator(`[data-rostro="${estado.facial}"]`).click();
   const capturar=residente.locator(MODAL_FACIAL+' [data-capturar]');
   assert.equal(await residente.locator('[data-consentimiento]').isChecked(),false);
   assert.equal(await capturar.isDisabled(),true,'Sin consentimiento no se puede capturar');
   await residente.locator('[data-consentimiento]').check();assert.equal(await capturar.isEnabled(),true);
   const registrado=await comando(residente,MODAL_FACIAL+' [data-capturar]',`/api/empleados/${estado.facial}/rostro`,201);
   assert.equal(registrado.idEmpleado,estado.facial);
   await residente.locator(MODAL_FACIAL).waitFor({state:'detached'});
   await residente.locator(`[data-revocar="${estado.facial}"]`).waitFor();
   assert.equal((await api(residente,'/api/empleados/rostros')).body.filter(r=>r.idEmpleado===estado.facial).length,1);
  });

  await escenario('fase4_marcacion_facial_entrada',async()=>{
   await irAsistencia(estado.obra,ENROLADA);
   const r=await comando(residente,'#fcMarcar','/api/asistencias/facial',201);
   assert.equal(r.clasificacion,'ACEPTADO');assert.equal(r.empleado.idEmpleado,estado.facial);assert.equal(r.asistencia.metodoEntrada,'FACIAL');
   assert.match(await textoCamara('#panelFacial'),/Entrada registrada: Trabajador Facial/);
   assert.match(await residente.locator('#fcUltimas').innerText(),/Trabajador Facial[\s\S]*Entrada[\s\S]*Facial/);
   const filas=await asistencia(estado.facial,estado.obra);assert.equal(filas.length,1);assert.ok(filas[0].horaEntrada);assert.equal(filas[0].horaSalida,null);
  });

  await escenario('fase4_marcacion_facial_salida',async()=>{
   await irAsistencia(estado.obra,ENROLADA,'SALIDA');
   const r=await comando(residente,'#fcMarcar','/api/asistencias/facial',201);
   assert.equal(r.asistencia.metodoSalida,'FACIAL');assert.match(await textoCamara('#panelFacial'),/Salida registrada: Trabajador Facial/);
   const filas=await asistencia(estado.facial,estado.obra);assert.equal(filas.length,1);assert.ok(filas[0].horaSalida>filas[0].horaEntrada);
  });

  await escenario('fase4_coincidencia_dudosa_confirmacion_1a1',async()=>{
   await irAsistencia(estado.obraDudosa,DUDOSA);
   const duda=await comando(residente,'#fcMarcar','/api/asistencias/facial',200);
   assert.equal(duda.clasificacion,'DUDOSO');assert.equal(duda.asistencia,null);assert.equal(duda.empleado.idEmpleado,estado.facial);
   await residente.locator('#fcConfirmacion:not(.hidden)').waitFor();
   assert.match(await residente.locator('#fcPregunta').innerText(),/Trabajador Facial/);
   assert.equal((await asistencia(estado.facial,estado.obraDudosa)).length,0,'Una duda no marca sin confirmacion');
   const confirmada=await comando(residente,'#fcConfirmar','/api/asistencias/facial',201);
   assert.equal(confirmada.asistencia.idEmpleado,estado.facial);assert.equal(confirmada.asistencia.metodoEntrada,'FACIAL');
   assert.equal((await asistencia(estado.facial,estado.obraDudosa)).length,1);
   assert.equal(await residente.locator('#fcConfirmacion').isHidden(),true);
  });

  await escenario('fase4_rostro_desconocido_y_respaldo_manual',async()=>{
   await irAsistencia(estado.obra,DESCONOCIDA);
   const r=await comando(residente,'#fcMarcar','/api/asistencias/facial',200);
   assert.equal(r.clasificacion,'RECHAZADO');assert.equal(r.asistencia,null);assert.equal(r.empleado,null);
   assert.match(await textoCamara('#panelFacial'),/no reconocido/);
   await residente.locator('#fcManual').click();await listo(residente);
   assert.equal(await residente.locator('#asObra').inputValue(),String(estado.obra));assert.equal(await residente.locator('#asFecha').inputValue(),fecha());
   // La marca facial de hoy queda protegida frente al lote manual.
   const protegida=residente.locator(`#tbAsisMatrix tr[data-emp="${estado.facial}"]`);
   assert.equal(await protegida.locator('.as-chk').isChecked(),false);assert.equal(await protegida.locator('.as-facial').isVisible(),true);
   for(const fila of await residente.locator('#tbAsisMatrix tr').all())await fila.locator('.as-chk').setChecked((await fila.getAttribute('data-emp'))===String(estado.manual));
   const lote=await comando(residente,'#formAsisLote button[type=submit]','/api/asistencias/lote',201);
   assert.equal(lote.length,1);assert.equal(lote[0].idEmpleado,estado.manual);assert.equal(lote[0].metodoEntrada,'MANUAL');
   assert.equal((await asistencia(estado.facial,estado.obra))[0].metodoEntrada,'FACIAL');
  });

  await escenario('fase4_responsive_movil_360x800',async()=>{
   await residente.setViewportSize({width:1366,height:768});await navegar(residente,'Asistencia');
   await residente.setViewportSize({width:360,height:800});
   await comprobarSinDesborde(residente);await comprobarTarjetas(residente);
   await comprobarObjetivosTactiles(residente,'#moduleContainer button');
   await comprobarObjetivosTactiles(residente,'#panelFacial .segmentado span');
   const m=await medirMarcacion(residente);
   assert.ok(m.resumen.y>=m.panel.abajo-1,'En movil el resumen va debajo de la camara');
   assert.ok(m.vista.alto>m.vista.ancho,'La camara es vertical en movil');
   await residente.screenshot({path:'target/ui-fase4-asistencia-360x800.png',fullPage:true});
   await residente.setViewportSize({width:1366,height:768});await navegar(residente,'Personal');
   await residente.setViewportSize({width:360,height:800});
   await comprobarSinDesborde(residente);await comprobarTarjetas(residente);
   await comprobarObjetivosTactiles(residente,'#moduleContainer button');
   await residente.locator(`[data-rostro="${estado.manual}"]`).click();
   await comprobarSinDesborde(residente);await comprobarObjetivosTactiles(residente,MODAL_FACIAL+' button');
   await residente.screenshot({path:'target/ui-fase4-enrolamiento-360x800.png'});
   await residente.locator(MODAL_FACIAL+' [data-cerrar]').click();await residente.locator(MODAL_FACIAL).waitFor({state:'detached'});
  });

  await escenario('fase4_responsive_laptop_1366x768',async()=>{
   await residente.setViewportSize({width:1366,height:768});await navegar(residente,'Asistencia');
   await comprobarSinDesborde(residente);comprobarDosColumnas(await medirMarcacion(residente));
   await residente.screenshot({path:'target/ui-fase4-asistencia-1366x768.png',fullPage:true});
  });

  await escenario('fase4_responsive_monitor_2560x1440',async()=>{
   await residente.setViewportSize({width:2560,height:1440});await navegar(residente,'Asistencia');
   await comprobarSinDesborde(residente);
   const m=await medirMarcacion(residente);comprobarDosColumnas(m);
   assert.ok(m.camara.ancho<=32*m.rem+1,'Camara sin acotar: '+m.camara.ancho);
   assert.ok(m.panel.ancho<=40*m.rem+1,'Columna de camara sin acotar: '+m.panel.ancho);
   assert.ok(m.vista.alto<1440*0.6,'La vista de camara ocupa demasiado alto');
   assert.ok(m.resumen.ancho>=18*m.rem,'Panel lateral demasiado angosto');
   assert.match(await residente.locator('#fcUltimas').innerText(),/Facial|Manual|Sin marcaciones/);
   await residente.screenshot({path:'target/ui-fase4-asistencia-2560x1440.png'});
  });

  await escenario('fase4_terminal_autorizado_obra_aislada_y_cierre',async()=>{
   const terminal=await abrir('residente');
   const panel=await nuevaPagina(terminal.context());await panel.goto(base+'/');await listo(panel);
   await terminal.goto(base+'/marcar-asistencia');
   await terminal.locator('#habilitarTerminal').waitFor({state:'visible'});
   await terminal.locator('#obraTerminal').selectOption(String(estado.obraTerminal));
   await terminal.locator('#habilitarTerminal button').click();
   await terminal.locator('#marcacionTerminal').waitFor({state:'visible'});
   assert.equal(await terminal.locator('#obraActual').innerText(),'Obra Terminal F4');
   await panel.waitForURL('**/marcar-asistencia');
   await terminal.bringToFront();
   const prohibida=await terminal.evaluate(async()=>({status:(await fetch('/api/empleados')).status}));
   assert.equal(prohibida.status,403);
   const marcar=async()=>{
    const respuesta=terminal.waitForResponse(r=>r.url().endsWith('/api/terminal-asistencia/marcar')&&r.request().method()==='POST',{timeout:30000});
    await terminal.locator('#marcarTerminal').click();
    const r=await respuesta;assert.equal(r.status(),200,await r.text());
    const datos=await r.json();assert.ok(datos.asistencia,JSON.stringify(datos));assert.equal(datos.asistencia.idObra,estado.obraTerminal);
    await terminal.waitForFunction(()=>!document.getElementById('marcarTerminal').disabled);
   };
   await marcar();
   await terminal.locator('[name="tipoTerminal"][value="SALIDA"]').check();
   await marcar();
   const boton=await terminal.locator('#marcarTerminal').boundingBox();assert.ok(boton.y+boton.height<=768,'La acción de marcar debe estar visible sin scroll en laptop');
   await terminal.screenshot({path:'target/ui-terminal-1366x768.png',fullPage:true});
   await terminal.setViewportSize({width:360,height:800});
   assert.ok(await terminal.evaluate(()=>document.documentElement.scrollWidth<=innerWidth));
   await terminal.screenshot({path:'target/ui-terminal-360x800.png',fullPage:true});
   await terminal.goto(base+'/');assert.ok(terminal.url().endsWith('/marcar-asistencia'));
   await terminal.locator('#cerrarTerminal').click();
   await terminal.locator('#accesoTerminal').waitFor({state:'visible'});
   assert.equal(await terminal.evaluate(async()=>(await fetch('/api/terminal-asistencia')).status),401);
  });
 }finally{for(const context of contextos)await context.close();}
};
