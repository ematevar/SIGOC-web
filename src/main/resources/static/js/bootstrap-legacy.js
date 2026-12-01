// Puentes clasicos temporales; la implementacion vive en modulos ES.
let sesion,api,MODULOS,cargarAlertasStock;
let sidebarNav,moduleContainer,viewTitle,globalAlert,stockAlertBanner,modalClave,btnCancelarClave,hoyIso,esc,mostrarAlerta,ocultarAlerta;
let moduloActual='INICIO';
const vistasModulares={};
async function cargarVistasModulares(contexto) {}
const inicioCore=Promise.all([
 import('./core/api-client.js'),import('./core/sesion.js'),import('./core/presentacion.js')
]).then(([http,estado,ui])=>{
 sesion=estado.leerSesion(document.body.dataset);
 api=http.crearApi({fetchImpl:(...args)=>fetch(...args),leerCsrf:()=>sesion.csrfToken,sesionExpirada:()=>{window.location.href='/login';}});
 ({sidebarNav,moduleContainer,viewTitle,globalAlert,stockAlertBanner,modalClave,btnCancelarClave,hoyIso,esc,mostrarAlerta,ocultarAlerta}=ui.crearPresentacion(document));
 MODULOS = [
    { id: 'INICIO', label: 'Panel Principal', roles: ['ADMIN', 'GERENTE', 'RESIDENTE', 'ALMACENERO', 'CONTADOR'] },
    { id: 'OBRAS', label: 'Obras', roles: ['GERENTE', 'RESIDENTE', 'ALMACENERO', 'CONTADOR'] },
    { id: 'PARTIDAS', label: 'Partidas y Presupuesto', roles: ['GERENTE', 'RESIDENTE', 'CONTADOR'] },
    { id: 'AVANCES', label: 'Avances Físicos', roles: ['GERENTE', 'RESIDENTE', 'CONTADOR'] },
    { id: 'MATERIALES', label: 'Materiales y Stock', roles: ['GERENTE', 'ALMACENERO', 'RESIDENTE', 'CONTADOR'] },
    { id: 'PROVEEDORES', label: 'Proveedores', roles: ['GERENTE', 'ALMACENERO', 'CONTADOR'] },
    { id: 'COMPRAS', label: 'Compras de Materiales', roles: ['GERENTE', 'ALMACENERO', 'CONTADOR'] },
    { id: 'CONSUMOS', label: 'Consumo de Materiales', roles: ['GERENTE', 'RESIDENTE', 'ALMACENERO', 'CONTADOR'] },
    { id: 'PERSONAL', label: 'Personal', roles: ['GERENTE', 'RESIDENTE', 'CONTADOR'] },
    { id: 'ASISTENCIA', label: 'Asistencia', roles: ['GERENTE', 'RESIDENTE', 'CONTADOR'] },
    { id: 'PRODUCCION', label: 'Producción Diaria', roles: ['GERENTE', 'RESIDENTE', 'CONTADOR'] },
    { id: 'FINANZAS', label: 'Finanzas y Planillas', roles: ['GERENTE', 'CONTADOR'] },
    { id: 'CLIENTES', label: 'Clientes', roles: ['GERENTE', 'RESIDENTE', 'CONTADOR'] },
    { id: 'VALORIZACIONES', label: 'Valorizaciones y Facturas', roles: ['GERENTE', 'RESIDENTE', 'CONTADOR'] },
    { id: 'PAGOS', label: 'Pasarela de Pagos', roles: ['GERENTE', 'CONTADOR'] },
    { id: 'REPORTES', label: 'Reportes Gerenciales', roles: ['GERENTE', 'CONTADOR'] },
    { id: 'AUDITORIA', label: 'Bitácora de Auditoría', roles: ['GERENTE'] },
    { id: 'USUARIOS', label: 'Usuarios y Roles', roles: ['ADMIN'] }
];


});
