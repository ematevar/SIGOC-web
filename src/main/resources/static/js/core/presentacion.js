/** Referencias y alertas de la shell; el documento se recibe al componer. */
export function crearPresentacion(document){
const sidebarNav = document.getElementById('sidebarNav');
const moduleContainer = document.getElementById('moduleContainer');
const viewTitle = document.getElementById('viewTitle');
const globalAlert = document.getElementById('globalAlert');
const stockAlertBanner = document.getElementById('stockAlertBanner');
const modalClave = document.getElementById('modalClave');
const btnCancelarClave = document.getElementById('btnCancelarClave');
const hoyIso = () => new Intl.DateTimeFormat('en-CA', {timeZone:'America/Lima',year:'numeric',month:'2-digit',day:'2-digit'}).format(new Date());

function esc(v) {
    if (v === null || v === undefined) return '';
    return String(v)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#39;');
}

function mostrarAlerta(msg, tipo = 'success') {
    globalAlert.className = `alert ${tipo === 'error' ? 'alert-error' : tipo === 'warning' ? 'alert-warning' : 'alert-success'}`;
    globalAlert.textContent = msg;
    globalAlert.classList.remove('hidden');
}

function ocultarAlerta() {
    globalAlert.classList.add('hidden');
}


return {sidebarNav,moduleContainer,viewTitle,globalAlert,stockAlertBanner,modalClave,btnCancelarClave,hoyIso,esc,mostrarAlerta,ocultarAlerta};
}
