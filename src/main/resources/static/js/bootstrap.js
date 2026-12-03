import {crearApi} from './core/api-client.js?v=fase3';
import {leerSesion} from './core/sesion.js?v=fase3';
import {crearPresentacion} from './core/presentacion.js?v=fase3';
import {iniciarAplicacion} from './shell.js?v=fase3';
/** Entrada unica, diferida por ES modules; no publica servicios ni renderers globales. */
export const arranque=(async()=>{
 if(document.readyState==='loading')await new Promise(resolve=>document.addEventListener('DOMContentLoaded',resolve,{once:true}));
 const sesion=leerSesion(document.body.dataset);
 const api=crearApi({fetchImpl:(...args)=>fetch(...args),leerCsrf:()=>sesion.csrfToken,sesionExpirada:()=>{window.location.href='/login';}});
 return iniciarAplicacion({sesion,api,...crearPresentacion(document)});
})();
