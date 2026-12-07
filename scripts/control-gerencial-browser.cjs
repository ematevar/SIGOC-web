const {chromium}=require('playwright');
const assert=require('node:assert/strict');
const fs=require('node:fs');
const base=process.env.SIGOC_BROWSER_BASE_URL;
assert.match(base||'',/^http:\/\/127\.0\.0\.1:\d+$/);
const resultado={passed:false,browser_closed:false,errores:[],externos:[],escenarios:[]};
let browser;
async function esperar(page){await page.waitForFunction(()=>!document.getElementById('moduleContainer').textContent.includes('Cargando...'));}
async function login(context,usuario){
    const p=await context.newPage();
    p.setDefaultTimeout(15000);
    p.on('pageerror',e=>resultado.errores.push(String(e)));
    await p.route('**/*',r=>{
        const url=new URL(r.request().url());
        if(/^https?:$/.test(url.protocol)&&url.origin!==base){resultado.externos.push(url.origin);return r.abort();}
        return r.continue();
    });
    await p.goto(base+'/login');await p.locator('#captchaDisplay img').waitFor();
    await p.locator('#username').fill(usuario);await p.locator('#password').fill('PruebaControlabc9');
    await p.locator('#captchaInput').fill('CTRL42');await p.locator('#btnLogin').click();await p.waitForURL(base+'/');
    await esperar(p);return p;
}
async function accion(page,selector,ruta,metodo='POST'){
    const respuesta=page.waitForResponse(r=>new URL(r.url()).pathname===ruta&&r.request().method()===metodo);
    await page.locator(selector).click();const r=await respuesta;assert.ok(r.status()<300,await r.text());return r.json();
}
async function api(page,ruta,method='GET',body,csrf=true){
    return page.evaluate(async({ruta,method,body,csrf})=>{
        const r=await fetch(ruta,{method,headers:{'Content-Type':'application/json',...(csrf?{'X-CSRF-TOKEN':document.body.dataset.csrf}:{})},...(body?{body:JSON.stringify(body)}:{})});
        return {status:r.status,datos:await r.json()};
    },{ruta,method,body,csrf});
}
(async()=>{
    try {
        browser=await chromium.launch({headless:true,...(process.platform==='win32'?{channel:'msedge'}:{})});
        const c=await browser.newContext({viewport:{width:1440,height:1000}});
        const p=await login(c,'fixture-usuario-5');
        await p.locator('#controlEvm canvas').waitFor();await p.evaluate(()=>document.fonts.ready);
        assert.equal(await p.locator('#controlDatos canvas').count(),5);
        const r=await api(p,'/api/reportes/tablero?idObra=100');assert.equal(r.status,200);
        assert.equal(r.datos.global.pv,500);assert.equal(r.datos.global.ev,400);assert.equal(r.datos.global.ac,310);
        assert.equal(r.datos.obras[0].costosSinImputar,100);
        assert.equal((await api(p,'/api/finanzas/egresos/921/partida','PUT',{idPartida:200})).status,403);
        const cabecera=await p.request.get(base+'/');
        assert.doesNotMatch(cabecera.headers()['content-security-policy'],/https:\/\/|unsafe-eval/);
        await p.screenshot({path:'target/control-gerencial-desktop.png',fullPage:true});
        for(const width of [390,360]){
            await p.setViewportSize({width,height:844});
            await p.waitForFunction(()=>document.getElementById('appSidebar').getBoundingClientRect().right<=0);
            await p.waitForFunction(()=>document.querySelector('#controlEvm canvas').getBoundingClientRect().width<=innerWidth);
            await p.waitForFunction(()=>document.documentElement.scrollWidth<=innerWidth);
            assert.equal(await p.evaluate(()=>document.documentElement.scrollWidth<=innerWidth),true);
            await p.locator('#controlCpi').hover();
            assert.equal(await p.evaluate(()=>document.documentElement.scrollWidth<=innerWidth),true);
            await p.mouse.move(2,2);
            await p.evaluate(()=>{globalThis.echarts.getInstanceByDom(document.getElementById('controlCpi')).dispatchAction({type:'hideTip'});});
            await p.evaluate(()=>new Promise(r=>requestAnimationFrame(()=>requestAnimationFrame(r))));
            await p.screenshot({path:`target/control-gerencial-${width}.png`,fullPage:true});
        }
        resultado.escenarios.push('tablero_cinco_graficos_evm_csp_local_responsive_390_360');
        await p.route('**/api/reportes-inteligentes?*',route=>route.fulfill({status:200,contentType:'application/json',body:JSON.stringify({reporte:{titulo:'Evaluación sintética de aceptación',columnas:['Obra','Señal'],filas:[['Obra F0','Revisar con evidencia']]},notas:['Resultado sintético de prueba']})}));
        await p.locator('#controlAnalizar').click();await p.waitForFunction(()=>document.querySelectorAll('#controlAlertas table').length===2);
        assert.match(await p.locator('#controlAlertas').innerText(),/Revisar con evidencia/);
        await p.unroute('**/api/reportes-inteligentes?*');
        await p.route('**/api/reportes-inteligentes?*',route=>route.fulfill({status:503,contentType:'application/json',body:JSON.stringify({message:'Servicio de prueba no disponible'})}));
        await p.locator('#controlAnalizar').click();await p.getByText('Servicio no disponible. Puedes reintentar sin perder los indicadores.').first().waitFor();
        assert.equal(await p.locator('#controlDatos canvas').count(),5);
        await p.unroute('**/api/reportes-inteligentes?*');
        resultado.escenarios.push('analitica_resumen_y_degradacion_sin_perder_evm');

        await p.setViewportSize({width:1440,height:1000});
        await p.locator('#controlObra').selectOption('100');
        await accion(p,'#controlFiltro button','/api/reportes/tablero','GET');
        await p.locator('#controlEvm canvas').waitFor();
        await p.evaluate(()=>{window.__graficoAnterior=document.getElementById('controlEvm');});
        await p.locator('[data-gantt="100"]').click();
        await p.locator('.gantt-table').waitFor();assert.equal(await p.locator('#avObra').inputValue(),'100');
        assert.equal(await p.evaluate(()=>globalThis.echarts.getInstanceByDom(window.__graficoAnterior)==null),true);
        resultado.escenarios.push('filtro_obra_acceso_gantt_limpieza_graficos');
        await p.getByRole('button',{name:'Consumo de Materiales',exact:true}).click();
        await p.locator('#formAutorizacionConsumo').waitFor();
        await p.locator('#auLimite').fill('120');await p.locator('#auMotivo').fill('Evidencia de campo revisada por gerente');
        await accion(p,'#formAutorizacionConsumo button','/api/consumos/autorizaciones');
        resultado.escenarios.push('autorizacion_gerente_desde_interfaz');
        await c.close();
        const cc=await browser.newContext();const pc=await login(cc,'fixture-usuario-4');
        assert.equal(await pc.locator('#controlDatos').count(),0);
        await pc.getByRole('button',{name:'Finanzas y Planillas',exact:true}).click();
        await pc.locator('[data-ftab="egr"]').click();await pc.locator('#imEgreso').selectOption('921');
        await pc.waitForFunction(()=>!document.getElementById('imPartida').disabled);
        await pc.locator('#imPartida option[value="200"]').waitFor({state:'attached'});
        await pc.locator('#imPartida').selectOption('200');
        await accion(pc,'#formImputacion button','/api/finanzas/egresos/921/partida','PUT');
        const actualizado=await api(pc,'/api/reportes/tablero?idObra=100');
        assert.equal(actualizado.datos.obras[0].costosSinImputar,0);assert.equal(actualizado.datos.global.ac,310);
        assert.equal((await api(pc,'/api/finanzas/egresos/921/partida','PUT',{idPartida:null},false)).status,403);
        resultado.escenarios.push('imputacion_contador_sin_doble_conteo_csrf');await cc.close();
        const cr=await browser.newContext();const pr=await login(cr,'fixture-usuario-2');
        assert.equal((await api(pr,'/api/reportes/tablero')).status,403);
        await pr.getByRole('button',{name:'Avances Físicos',exact:true}).click();
        await pr.locator('#avMetodo').selectOption('METRADO');await pr.locator('#avMetrado').fill('60');
        await pr.locator('#avFecha').fill(await pr.locator('#avFecha').inputValue());
        const avance=await accion(pr,'#formAvance button','/api/avances');assert.equal(avance.avance.porcentajeAvance,60);
        assert.equal(avance.avance.metradoEjecutado,60);
        resultado.escenarios.push('metrado_desde_interfaz_residente_permiso_reportes');await cr.close();
        assert.deepEqual(resultado.errores,[]);assert.deepEqual(resultado.externos,[]);resultado.passed=true;
    } catch(e){console.error(e);resultado.error=String(e);process.exitCode=1;}
    finally {if(browser){await browser.close();resultado.browser_closed=true;}fs.writeFileSync('target/control-gerencial-browser.json',JSON.stringify(resultado,null,2));}
})();
