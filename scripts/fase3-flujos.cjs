const assert=require('node:assert/strict');
module.exports=async({browser,base,escenario,nuevaPagina,login,navegar,listo})=>{
 const paginas=new Map();const estado={};
 const fecha=(dias=0)=>{const d=new Date();d.setUTCDate(d.getUTCDate()+dias);return d.toISOString().slice(0,10);};
 async function pagina(rol){if(!paginas.has(rol)){const context=await browser.newContext({acceptDownloads:true});const page=await nuevaPagina(context);await login(page,rol.toLowerCase());paginas.set(rol,{page,context});}return paginas.get(rol).page;}
 async function api(page,url,method='GET',body){return page.evaluate(async({url,method,body})=>{
  const r=await fetch(url,{method,credentials:'same-origin',headers:{'Content-Type':'application/json','X-CSRF-TOKEN':document.body.dataset.csrf},...(body?{body:JSON.stringify(body)}:{})});
  const text=await r.text();return {status:r.status,body:text?JSON.parse(text):null};
 },{url,method,body});}
 async function accion(page,selector,url,method,status=201){
  let cantidad=0;const contar=r=>{if(new URL(r.url()).pathname===url && r.method()===method)cantidad++;};page.on('request',contar);
  try{
   const espera=page.waitForResponse(r=>new URL(r.url()).pathname===url && r.request().method()===method);
   await page.locator(selector).click();const response=await espera;await response.finished();await listo(page);
   assert.equal(response.status(),status,await response.text());assert.equal(cantidad,1,'Un solo comando por accion, incluso tras volver a la pantalla');
   return status===204?null:await response.json();
  }finally{page.off('request',contar);}
 }
 async function llenar(page,datos){for(const [id,value]of Object.entries(datos))await page.locator('#'+id).fill(String(value));}
 try{
  await escenario('obras_alta_edicion_cierre_y_baja',async()=>{
   const p=await pagina('GERENTE');await navegar(p,'Obras');
   await llenar(p,{obNombre:'Obra modular F3',obCliente:'Cliente registrado F3',obUbicacion:'Lima',obPresup:1000,obIni:fecha(-7),obFin:fecha(30)});
   const obra=await accion(p,'#formObra button[type=submit]','/api/obras','POST');estado.obra=obra.idObra;
   await p.locator(`[data-edit="${estado.obra}"]`).click();await p.locator('#obNombre').fill('Obra modular F3 editada');
   await accion(p,'#formObra button[type=submit]',`/api/obras/${estado.obra}`,'PUT',200);
   assert.equal((await api(p,'/api/obras')).body.find(o=>o.idObra===estado.obra).nombre,'Obra modular F3 editada');
   const auxiliar=await api(p,'/api/obras','POST',{nombre:'Obra cierre F3',cliente:'Cliente F3',ubicacion:'Lima',presupuestoTotal:100,fechaInicioPlan:fecha(-7),fechaFinPlan:fecha(30),estado:'En Ejecución'});assert.equal(auxiliar.status,201);
   await navegar(p,'Obras');await accion(p,`[data-close="${auxiliar.body.idObra}"]`,`/api/obras/${auxiliar.body.idObra}/cerrar`,'POST',204);
   assert.equal((await api(p,'/api/obras')).body.find(o=>o.idObra===auxiliar.body.idObra).operable,false);
   await accion(p,`[data-del="${auxiliar.body.idObra}"]`,`/api/obras/${auxiliar.body.idObra}`,'DELETE',204);
  });
  await escenario('partidas_y_material_presupuestado',async()=>{
   const p=await pagina('RESIDENTE');await navegar(p,'Partidas y Presupuesto');await p.locator('#parObraSel').selectOption(String(estado.obra));await listo(p);
   await llenar(p,{parNombre:'Partida modular F3',parUnidad:'m2',parMetrado:100,parPeso:100});
   const partida=await accion(p,'#formPartida button[type=submit]','/api/partidas','POST');estado.partida=partida.idPartida;
   await p.locator(`[data-mats="${estado.partida}"]`).click();await listo(p);await p.locator('#pmMaterial').selectOption('300');await p.locator('#pmCant').fill('10');
   await accion(p,'#formMatPartida button[type=submit]',`/api/partidas/${estado.partida}/materiales`,'POST',200);
   const mats=await api(p,`/api/partidas/${estado.partida}/materiales`);assert.equal(mats.body.length,1);assert.equal(mats.body[0].idMaterial,300);
  });
  await escenario('avance_fisico_y_porcentaje_ponderado',async()=>{
   const p=await pagina('RESIDENTE');await navegar(p,'Avances Físicos');await p.locator('#avObra').selectOption(String(estado.obra));await listo(p);
   await p.locator('#avPartida').selectOption(String(estado.partida));await llenar(p,{avFecha:fecha(-1),avPct:50,avObs:'Evidencia sintetica F3'});
   await accion(p,'#formAvance button[type=submit]','/api/avances','POST');
   assert.match(await p.locator('#avPctTxt').innerText(),/50\.00%/);
  });
  await escenario('clientes_DNI_RUC_normalizacion_edicion_y_baja',async()=>{
   const p=await pagina('GERENTE');await navegar(p,'Clientes');await p.locator('#clTipo').selectOption('DNI');
   assert.equal(await p.locator('#clDoc').getAttribute('maxlength'),'8');
   await p.locator('#clDoc').fill('12ab3456');assert.match(await p.locator('#clDoc').inputValue(),/^\d+$/);
   await llenar(p,{clDoc:'123',clNombre:'Cliente modular F3',clTel:'952123456'});
   assert.equal(await p.locator('#formCliente').evaluate(f=>f.checkValidity()),false);
   await p.locator('#clDoc').fill('87654321');
   const cliente=await accion(p,'#formCliente button[type=submit]','/api/clientes','POST');
   await p.locator(`[data-editc="${cliente.idCliente}"]`).click();await p.locator('#clNombre').fill('Cliente F3 actualizado');
   await accion(p,'#formCliente button[type=submit]',`/api/clientes/${cliente.idCliente}`,'PUT',200);
   assert.equal((await api(p,'/api/clientes')).body.find(c=>c.idCliente===cliente.idCliente).nombreRazonSocial,'Cliente F3 actualizado');
   await accion(p,`[data-delc="${cliente.idCliente}"]`,`/api/clientes/${cliente.idCliente}`,'DELETE',204);
   await llenar(p,{clDoc:'20609998887',clNombre:'Empresa modular F3',clTel:'952123456'});
   const empresa=await accion(p,'#formCliente button[type=submit]','/api/clientes','POST');assert.equal(empresa.tipoDocumento,'RUC');
   await accion(p,`[data-delc="${empresa.idCliente}"]`,`/api/clientes/${empresa.idCliente}`,'DELETE',204);
  });

  // ESCENARIOS_SIGUIENTES
 }finally{for(const {context}of paginas.values())await context.close();}
};
