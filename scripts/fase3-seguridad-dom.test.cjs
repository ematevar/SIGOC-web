const {test}=require('node:test');
const assert=require('node:assert/strict');
const fs=require('node:fs');
const path=require('node:path');
const http=require('node:http');
const {chromium}=require('playwright');
const root=path.resolve(__dirname,'../src/main/resources/static');

test('el sanitizador real bloquea XSS HTML/SVG y conserva tablas, formularios y gráficos',async()=>{
    const server=http.createServer((req,res)=>{
        if(req.url==='/') {res.setHeader('Content-Type','text/html');res.end('<!doctype html><div id="destino"></div><script type="module">import {montarHtmlSeguro} from "/js/core/dom-seguro.js?v=fase3";window.montar=montarHtmlSeguro;</script>');return;}
        const file=path.resolve(root,'.'+new URL(req.url,'http://local').pathname);
        if(!file.startsWith(root+path.sep)||!fs.existsSync(file)){res.writeHead(404);res.end();return;}
        res.setHeader('Content-Type','text/javascript');res.end(fs.readFileSync(file));
    });
    await new Promise(resolve=>server.listen(0,'127.0.0.1',resolve));
    let browser;
    try{
        browser=await chromium.launch(process.platform==='win32'?{channel:'msedge',headless:true}:{headless:true});
        const page=await browser.newPage();
        await page.goto('http://127.0.0.1:'+server.address().port);
        await page.waitForFunction(()=>typeof window.montar==='function');
        const result=await page.evaluate(async()=>{
            window.xss=0;const d=document.getElementById('destino');
            const ataques=[
                '<img src=x onerror="window.xss=1">',
                '<svg onload="window.xss=1"><script>window.xss=1</script></svg>',
                '<a href="javascript:window.xss=1">enlace</a>',
                '<iframe srcdoc="<script>parent.xss=1</script>"></iframe>',
                '<svg><foreignObject><img src=x onerror="window.xss=1"></foreignObject></svg>',
                '<math><mtext><table><mglyph><style><!--</style><img title="--><img src=x onerror=window.xss=1>">',
                '<svg><a xlink:href="javascript:window.xss=1"><text>abrir</text></a></svg>',
                '<svg><animate attributeName="href" values="javascript:window.xss=1" /></svg>',
                '<form id="attributes"><input name="__proto__"></form>',
                '<object data="data:text/html,<script>parent.xss=1</script>"></object>'
            ];
            for(const ataque of ataques){
                window.montar(d,ataque);
                for(const el of d.querySelectorAll('*'))for(const a of el.attributes){
                    if(/^on/i.test(a.name)||/^(?:javascript|vbscript):/i.test(a.value.replace(/[\s\u0000-\u001f]/g,'')))throw new Error('Atributo ejecutable conservado');
                }
                if(d.querySelector('script,iframe,object,foreignObject,animate'))throw new Error('Nodo ejecutable conservado');
                d.querySelector('a')?.dispatchEvent(new MouseEvent('click', {bubbles:true}));
                await new Promise(resolve=>setTimeout(resolve,20));
                if(window.xss)throw new Error('XSS ejecutado');
            }
            const tabla=document.createElement('table'),body=document.createElement('tbody');tabla.append(body);
            window.montar(body,'<tr><td>Dato &amp; seguro</td><td><button data-editar="1">Editar</button></td></tr>');
            if(body.rows.length!==1||body.rows[0].cells[0].textContent!=='Dato & seguro'||!body.querySelector('[data-editar="1"]'))throw new Error('Tabla alterada');
            window.montar(d,'<form id="formSeguro"><select id="obra"><option value="1">Obra</option></select><input required></form><svg viewBox="0 0 10 10"><rect width="4" height="5"><title>Seguro</title></rect></svg>');
            if(!d.querySelector('#formSeguro input[required]')||!d.querySelector('svg rect title'))throw new Error('Formulario/SVG alterado');
            return {ataques:ataques.length,xss:window.xss};
        });
        assert.equal(result.ataques,10);assert.equal(result.xss,0);
    }finally{
        if(browser)await browser.close();await new Promise(resolve=>server.close(resolve));
    }
});

test('las vistas no escriben HTML dinámico fuera del sanitizador',()=>{
    function files(dir){return fs.readdirSync(dir,{withFileTypes:true}).flatMap(e=>e.isDirectory()&&e.name!=='vendor'?files(path.join(dir,e.name)):e.isFile()?[path.join(dir,e.name)]:[]);}
    for(const file of files(path.join(root,'js')).filter(f=>f.endsWith('.js'))){
        assert.doesNotMatch(fs.readFileSync(file,'utf8'),/\.(?:innerHTML|outerHTML)\s*=|\.insertAdjacentHTML\s*\(/,file);
    }
});

test('el sanitizador servido coincide con la dependencia fijada en el lockfile',()=>{
    const leer=p=>fs.readFileSync(p,'utf8').replace(/\r\n/g,'\n');
    const declarado=JSON.parse(leer(path.join(__dirname,'package.json'))).devDependencies.dompurify;
    const instalado=JSON.parse(leer(path.join(__dirname,'node_modules/dompurify/package.json'))).version;
    assert.equal(declarado,instalado);
    assert.equal(leer(path.join(root,'js/core/vendor/purify.es.mjs')),leer(path.join(__dirname,'node_modules/dompurify/dist/purify.es.mjs')));
    assert.ok(fs.existsSync(path.join(root,'js/core/vendor/DOMPurify-LICENSE')));
});

test('CAPTCHA monta solo PNG binario y rechaza URLs y contenido ejecutable',async()=>{
    let payload;
    const server=http.createServer((req,res)=>{
        if(req.url==='/api/auth/captcha'){
            res.setHeader('Content-Type','application/json');res.end(JSON.stringify({imagenDataUri:payload}));return;
        }
        if(req.url==='/js/login.js'){
            res.setHeader('Content-Type','text/javascript');res.end(fs.readFileSync(path.join(root,'js/login.js')));return;
        }
        res.setHeader('Content-Type','text/html');
        res.end('<!doctype html><div id="captchaDisplay"></div><input id="captchaInput"><button id="btnRefreshCaptcha"></button><form id="loginForm"></form><div id="loginError"></div><script src="/js/login.js"></script>');
    });
    await new Promise(resolve=>server.listen(0,'127.0.0.1',resolve));
    let browser;
    try{
        browser=await chromium.launch(process.platform==='win32'?{channel:'msedge',headless:true}:{headless:true});
        const page=await browser.newPage();
        payload=await page.evaluate(()=>{const c=document.createElement('canvas');c.width=2;c.height=2;return c.toDataURL('image/png');});
        const base='http://127.0.0.1:'+server.address().port;
        await page.goto(base);
        await page.waitForFunction(()=>document.querySelector('#captchaDisplay img')?.naturalWidth===2);
        assert.match(await page.locator('#captchaDisplay img').getAttribute('src'),/^blob:/);
        for(const ataque of ['javascript:window.xss=1','data:text/html,<script>window.xss=1</script>',
                'data:image/png;base64,'+Buffer.from('<svg onload="window.xss=1"></svg>').toString('base64')]){
            payload=ataque;
            await page.click('#btnRefreshCaptcha');
            await page.waitForFunction(()=>document.getElementById('captchaDisplay').textContent==='ERR');
            assert.equal(await page.locator('#captchaDisplay img').count(),0);
            assert.equal(await page.evaluate(()=>window.xss||0),0);
        }
    }finally{
        if(browser)await browser.close();await new Promise(resolve=>server.close(resolve));
    }
});
