import {crearApi} from './core/crear-transporte.js?v=fase3';
import {montarHtmlSeguro} from './core/dom-seguro.js?v=fase3';
import {crearCamara, plantillaCamara, VIGENCIA_RETO_MS} from './capabilities/personal/camara-facial.js?v=fase3';

const $ = id => document.getElementById(id);
let csrf = document.querySelector('meta[name="csrf-token"]').content;
let camara;
let ocupado = false;
let borrarResultado;
let vencimiento;
const estado = mensaje => { $('estadoTerminal').textContent = mensaje; };
const api = crearApi({fetchImpl: fetch.bind(globalThis), leerCsrf: () => csrf, sesionExpirada: bloquearTerminal});

function bloquearTerminal() {
    camara?.detener();
    clearTimeout(borrarResultado);
    clearTimeout(vencimiento);
    $('marcacionTerminal').classList.add('hidden');
    $('habilitarTerminal').classList.add('hidden');
    $('cerrarTerminal').classList.add('hidden');
    $('accesoTerminal').classList.remove('hidden');
    $('resultadoTerminal').textContent = '';
    estado('El terminal necesita autorización del residente.');
}

function mostrarTerminal(datos) {
    csrf = datos.csrfToken;
    $('habilitarTerminal').classList.add('hidden');
    $('accesoTerminal').classList.add('hidden');
    $('marcacionTerminal').classList.remove('hidden');
    $('cerrarTerminal').classList.remove('hidden');
    $('obraActual').textContent = datos.nombreObra;
    estado('');
    montarHtmlSeguro($('camaraTerminal'), plantillaCamara());
    camara = crearCamara({raiz: $('camaraTerminal'), esVigente: () => !$('marcacionTerminal').classList.contains('hidden')});
    clearTimeout(vencimiento);
    vencimiento = setTimeout(bloquearTerminal, Math.max(0, Date.parse(datos.expiraEn) - Date.now()));
}

async function cargar() {
    try {
        const datos = await api('/api/terminal-asistencia');
        csrf = datos.csrfToken;
        if (datos.habilitado) return mostrarTerminal(datos);
        const obras = await api('/api/obras');
        $('obraTerminal').replaceChildren(...obras.filter(o => o.operable).map(o => {
            const opcion = document.createElement('option');
            opcion.value = o.idObra;
            opcion.textContent = o.nombre;
            return opcion;
        }));
        $('habilitarTerminal').classList.remove('hidden');
        $('habilitarTerminal').querySelector('button').disabled = !$('obraTerminal').options.length;
        estado($('obraTerminal').options.length ? 'El residente puede habilitar este equipo.' : 'No hay obras activas disponibles.');
    } catch (error) {
        bloquearTerminal();
        estado(error.message);
    }
}

$('habilitarTerminal').onsubmit = async evento => {
    evento.preventDefault();
    const boton = evento.currentTarget.querySelector('button');
    boton.disabled = true;
    try {
        const datos = await api('/api/terminal-asistencia/activar', {method: 'POST', body: {idObra: Number($('obraTerminal').value)}});
        // Avisar a otras pestañas del mismo navegador para retirar el panel ya mostrado.
        try { localStorage.setItem('sigoc.terminal-cambio', crypto.randomUUID()); } catch { /* El servidor mantiene la restricción. */ }
        mostrarTerminal(datos);
    } catch (error) { estado(error.message); }
    finally { boton.disabled = false; }
};

document.querySelectorAll('[name="tipoTerminal"]').forEach(radio => radio.addEventListener('change', () => {
    $('marcarTerminal').textContent = radio.value === 'ENTRADA' ? 'Marcar entrada' : 'Marcar salida';
}));

$('marcarTerminal').onclick = async () => {
    if (ocupado || !camara) return;
    ocupado = true;
    const tipo = document.querySelector('[name="tipoTerminal"]:checked').value;
    const controles = [$('marcarTerminal'), $('cambiarCamaraTerminal'), ...document.querySelectorAll('[name="tipoTerminal"]')];
    controles.forEach(c => { c.disabled = true; });
    clearTimeout(borrarResultado);
    $('resultadoTerminal').textContent = '';
    try {
        await camara.iniciar();
        const reto = await api('/api/terminal-asistencia/retos', {method: 'POST'});
        const capturas = await camara.secuencia(reto.pasos, {limiteMs: VIGENCIA_RETO_MS});
        const resultado = await api('/api/terminal-asistencia/marcar', {method: 'POST', body: {idReto: reto.idReto, tipo, capturas}});
        if ($('marcacionTerminal').classList.contains('hidden')) return;
        if (resultado.asistencia) {
            const hora = tipo === 'ENTRADA' ? resultado.asistencia.horaEntrada : resultado.asistencia.horaSalida;
            $('resultadoTerminal').textContent = `${tipo === 'ENTRADA' ? 'Entrada' : 'Salida'} registrada: ${resultado.empleado.nombresApellidos}, ${hora}.`;
        } else {
            $('resultadoTerminal').textContent = 'No se registró la marca. Reintenta o solicita al residente que revise tu identidad.';
        }
        $('resultadoTerminal').focus();
    } catch (error) {
        if (!$('marcacionTerminal').classList.contains('hidden')) $('resultadoTerminal').textContent = error.message;
    } finally {
        camara?.detener();
        camara?.reiniciarGuia();
        camara?.estado('Listo para la siguiente persona.');
        ocupado = false;
        controles.forEach(c => { c.disabled = false; });
        borrarResultado = setTimeout(() => { $('resultadoTerminal').textContent = ''; camara?.estado('Listo para la siguiente persona.'); }, 10000);
    }
};
$('cambiarCamaraTerminal').onclick = async () => {
    try { await camara?.cambiar(); } catch (error) { estado(error.message); }
};
$('cerrarTerminal').onclick = async () => {
    camara?.detener();
    try { await api('/api/terminal-asistencia/cerrar', {method: 'POST'}); bloquearTerminal(); }
    catch (error) { estado(error.message); }
};
globalThis.addEventListener('pagehide', () => { camara?.detener(); clearTimeout(borrarResultado); clearTimeout(vencimiento); });
await cargar();
