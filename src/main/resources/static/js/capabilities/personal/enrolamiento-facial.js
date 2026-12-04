import {montarHtmlSeguro} from '../../core/dom-seguro.js?v=fase3';
import {crearCamara,plantillaCamara} from './camara-facial.js?v=fase3';

/** Modal de enrolamiento facial con consentimiento explícito del trabajador. */

const CLAVE_CONSENTIMIENTO = 'sigoc.biometria.consentimiento';
const SECUENCIA_ENROLAMIENTO = ['FRENTE', 'GIRO_DERECHA', 'GIRO_IZQUIERDA'];

// El consentimiento recordado es por operador y trabajador: nunca vale para otra persona.
// Solo se guardan identificadores y la fecha, jamás imágenes.
function leerConsentimientos() {
    try {
        return JSON.parse(globalThis.localStorage.getItem(CLAVE_CONSENTIMIENTO)) || {};
    } catch {
        return {};
    }
}

function guardarConsentimientos(datos) {
    try {
        globalThis.localStorage.setItem(CLAVE_CONSENTIMIENTO, JSON.stringify(datos));
    } catch { /* sin almacenamiento: se volverá a pedir */ }
}

const llave = (sesion, idEmpleado) => `${sesion.username}:${idEmpleado}`;

export function olvidarConsentimiento(sesion, idEmpleado) {
    const datos = leerConsentimientos();
    delete datos[llave(sesion, idEmpleado)];
    guardarConsentimientos(datos);
}

export function abrirEnrolamiento({ empleado, sesion, api, esc, esVistaActual, alRegistrar }) {
    const recordado = leerConsentimientos()[llave(sesion, empleado.idEmpleado)];
    const fondo = document.createElement('div');
    fondo.className = 'modal-backdrop';
    montarHtmlSeguro(fondo, `
        <div class="modal-card modal-card-camara" role="dialog" aria-modal="true" aria-labelledby="rostroTitulo">
            <h3 id="rostroTitulo" class="modal-title">Registro facial</h3>
            <p class="modal-desc">${esc(empleado.nombresApellidos)} — ${esc(empleado.cargo)}</p>
            <label class="consentimiento">
                <input type="checkbox" data-consentimiento ${recordado ? 'checked' : ''}>
                <span>El trabajador autoriza el tratamiento de sus datos biométricos únicamente para el control de asistencia. No se guardan fotografías y puede revocarlo cuando quiera.</span>
            </label>
            ${recordado ? `<p class="modal-desc">Consentimiento ya marcado en este equipo el ${esc(recordado)}.</p>` : ''}
            ${plantillaCamara()}
            <div class="modal-actions">
                <button type="button" class="btn btn-secondary" data-cerrar>Cancelar</button>
                <button type="button" class="btn btn-secondary" data-cambiar>Cambiar cámara</button>
                <button type="button" class="btn btn-primary" data-capturar>Capturar y registrar</button>
            </div>
        </div>`);
    document.body.appendChild(fondo);

    let abierto = true;
    const q = selector => fondo.querySelector(selector);
    const camara = crearCamara({ raiz: fondo, esVigente: () => abierto && esVistaActual() });
    const consentimiento = q('[data-consentimiento]');
    const capturar = q('[data-capturar]');
    const cambiar = q('[data-cambiar]');

    function cerrar() {
        if (!abierto) return;
        abierto = false;
        camara.detener();
        clearInterval(vigilante);
        document.removeEventListener('keydown', alPulsar);
        fondo.remove();
    }
    const alPulsar = evento => { if (evento.key === 'Escape') cerrar(); };
    document.addEventListener('keydown', alPulsar);
    const vigilante = setInterval(() => { if (!esVistaActual()) cerrar(); }, 500);

    const actualizar = ocupado => {
        capturar.disabled = ocupado || !consentimiento.checked;
        cambiar.disabled = ocupado;
        consentimiento.disabled = ocupado;
    };
    consentimiento.onchange = () => actualizar(false);
    actualizar(false);
    q('[data-cerrar]').onclick = cerrar;
    cambiar.onclick = async () => {
        try { await camara.cambiar(); } catch (error) { camara.estado(error.message, 'error'); }
    };

    capturar.onclick = async () => {
        if (!consentimiento.checked) return;
        actualizar(true);
        try {
            const capturas = await camara.secuencia(SECUENCIA_ENROLAMIENTO,
                { tomas: paso => paso === 'FRENTE' ? 2 : 1 });
            await api(`/api/empleados/${empleado.idEmpleado}/rostro`, {
                method: 'POST',
                body: { consentimiento: true, capturas }
            });
            const datos = leerConsentimientos();
            datos[llave(sesion, empleado.idEmpleado)] = new Date().toLocaleDateString('es-PE');
            guardarConsentimientos(datos);
            cerrar();
            await alRegistrar();
        } catch (error) {
            if (!abierto) return;
            camara.reiniciarGuia();
            camara.estado(error.message, 'error');
            capturar.textContent = 'Reintentar';
            actualizar(false);
        }
    };

    // Vista previa inmediata para encuadrar; la captura empieza solo al pulsar el botón.
    camara.iniciar().catch(error => { if (abierto) camara.estado(error.message, 'error'); });
    consentimiento.focus();
}
