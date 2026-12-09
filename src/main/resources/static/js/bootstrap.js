import {crearApi} from './core/api-client.js?v=fase3';
import {leerSesion} from './core/sesion.js?v=fase3';
import {crearPresentacion} from './core/presentacion.js?v=fase3';
import {iniciarAplicacion} from './shell.js?v=fase3';
import {instalarValidacion} from './core/validacion.js?v=fase3';
// No conservar información administrativa al volver con el historial del terminal.
globalThis.addEventListener?.('pagehide', () => document.body.replaceChildren());
globalThis.addEventListener?.('pageshow', evento => { if (evento.persisted) window.location.reload(); });
globalThis.addEventListener?.('storage', evento => {
 if(evento.key === 'sigoc.terminal-cambio') {
  document.body.replaceChildren();
  window.location.replace('/marcar-asistencia');
 }
});
/** Entrada unica, diferida por ES modules; no publica servicios ni renderers globales. */
export const arranque=(async()=>{
 if(document.readyState==='loading')await new Promise(resolve=>document.addEventListener('DOMContentLoaded',resolve,{once:true}));
 const sesion=leerSesion(document.body.dataset);
 // Validación común de formularios y bloqueo de envíos duplicados mientras responde el servidor.
 const conEnvioUnico=instalarValidacion(document);
 const api=conEnvioUnico(crearApi({fetchImpl:(...args)=>fetch(...args),leerCsrf:()=>sesion.csrfToken,sesionExpirada:()=>{window.location.href='/login';}}));
 return iniciarAplicacion({sesion,api,...crearPresentacion(document)});
})();
