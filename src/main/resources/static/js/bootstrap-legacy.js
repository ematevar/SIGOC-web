// Puentes clasicos temporales; la implementacion vive en modulos ES.
let sesion,api,MODULOS,cargarAlertasStock;
let sidebarNav,moduleContainer,viewTitle,globalAlert,stockAlertBanner,modalClave,btnCancelarClave,hoyIso,esc,mostrarAlerta,ocultarAlerta;
let moduloActual='INICIO';
const vistasModulares={};
async function cargarVistasModulares(contexto) {
 const {crearVistaPagos}=await import('./capabilities/cobranza/pagos.js');
 Object.assign(vistasModulares,crearVistaPagos(contexto));
 const {crearVistaValorizaciones}=await import('./capabilities/cobranza/valorizaciones.js');
 Object.assign(vistasModulares,crearVistaValorizaciones(contexto));
 const {crearVistaReportes}=await import('./capabilities/reportes/vista.js');
 Object.assign(vistasModulares,crearVistaReportes(contexto));
 const {crearVistaFinanzas}=await import('./capabilities/finanzas/vista.js');
 Object.assign(vistasModulares,crearVistaFinanzas(contexto));
 const {crearVistasPersonal}=await import('./capabilities/personal/vistas.js');
 Object.assign(vistasModulares,crearVistasPersonal(contexto));
 const {crearVistasAbastecimiento}=await import('./capabilities/abastecimiento/vistas.js');
 Object.assign(vistasModulares,crearVistasAbastecimiento(contexto));
 const {crearVistaClientes}=await import('./capabilities/clientes/vista.js');
 Object.assign(vistasModulares,crearVistaClientes(contexto));
 const {crearVistasObras}=await import('./capabilities/obras/vistas.js');
 Object.assign(vistasModulares,crearVistasObras(contexto));}
const inicioCore=Promise.all([
 import('./core/api-client.js'),import('./core/sesion.js'),import('./core/presentacion.js')
]).then(([http,estado,ui])=>{
 sesion=estado.leerSesion(document.body.dataset);
 api=http.crearApi({fetchImpl:(...args)=>fetch(...args),leerCsrf:()=>sesion.csrfToken,sesionExpirada:()=>{window.location.href='/login';}});
 ({sidebarNav,moduleContainer,viewTitle,globalAlert,stockAlertBanner,modalClave,btnCancelarClave,hoyIso,esc,mostrarAlerta,ocultarAlerta}=ui.crearPresentacion(document));



});
