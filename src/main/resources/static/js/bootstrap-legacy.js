// Puentes clasicos temporales; la implementacion vive en modulos ES.
let sesion,api,MODULOS,cargarAlertasStock;
let sidebarNav,moduleContainer,viewTitle,globalAlert,stockAlertBanner,modalClave,btnCancelarClave,hoyIso,esc,mostrarAlerta,ocultarAlerta;
let moduloActual='INICIO';
const vistasModulares={};
async function cargarVistasModulares(contexto) {
 const {crearVistaPagos}=await import('./capabilities/cobranza/pagos.js?v=fase3');
 Object.assign(vistasModulares,crearVistaPagos(contexto));
 const {crearVistaValorizaciones}=await import('./capabilities/cobranza/valorizaciones.js?v=fase3');
 Object.assign(vistasModulares,crearVistaValorizaciones(contexto));
 const {crearVistaReportes}=await import('./capabilities/reportes/vista.js?v=fase3');
 Object.assign(vistasModulares,crearVistaReportes(contexto));
 const {crearVistaFinanzas}=await import('./capabilities/finanzas/vista.js?v=fase3');
 Object.assign(vistasModulares,crearVistaFinanzas(contexto));
 const {crearVistasPersonal}=await import('./capabilities/personal/vistas.js?v=fase3');
 Object.assign(vistasModulares,crearVistasPersonal(contexto));
 const {crearVistasAbastecimiento}=await import('./capabilities/abastecimiento/vistas.js?v=fase3');
 Object.assign(vistasModulares,crearVistasAbastecimiento(contexto));
 const {crearVistaClientes}=await import('./capabilities/clientes/vista.js?v=fase3');
 Object.assign(vistasModulares,crearVistaClientes(contexto));
 const {crearVistasObras}=await import('./capabilities/obras/vistas.js?v=fase3');
 Object.assign(vistasModulares,crearVistasObras(contexto));}
const inicioCore=Promise.all([
 import('./core/api-client.js?v=fase3'),import('./core/sesion.js?v=fase3'),import('./core/presentacion.js?v=fase3')
]).then(([http,estado,ui])=>{
 sesion=estado.leerSesion(document.body.dataset);
 api=http.crearApi({fetchImpl:(...args)=>fetch(...args),leerCsrf:()=>sesion.csrfToken,sesionExpirada:()=>{window.location.href='/login';}});
 ({sidebarNav,moduleContainer,viewTitle,globalAlert,stockAlertBanner,modalClave,btnCancelarClave,hoyIso,esc,mostrarAlerta,ocultarAlerta}=ui.crearPresentacion(document));



});
