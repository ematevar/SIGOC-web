import {montarHtmlSeguro} from '../../core/dom-seguro.js?v=fase3';
import {crearCamara,plantillaCamara,VIGENCIA_RETO_MS} from './camara-facial.js?v=fase3';

/** Marcación facial de entrada y salida con resumen del día y respaldo manual. */

const ULTIMAS_VISIBLES = 8;

export function plantillaMarcacion({ obras, esc }) {
    return `
        <div class="facial-layout">
            <div class="card" id="panelFacial">
                <h3>Marcación facial</h3>
                <div class="form-grid facial-controles">
                    <div class="form-group"><label for="fcObra">Obra</label><select id="fcObra">${obras.map(o => `<option value="${o.idObra}">${esc(o.nombre)}</option>`).join('')}</select></div>
                    <fieldset class="form-group segmentado">
                        <legend>Tipo de marcación</legend>
                        <label><input type="radio" name="fcTipo" value="ENTRADA" checked><span>Entrada</span></label>
                        <label><input type="radio" name="fcTipo" value="SALIDA"><span>Salida</span></label>
                    </fieldset>
                </div>
                ${plantillaCamara()}
                <div class="facial-confirmacion hidden" id="fcConfirmacion">
                    <p id="fcPregunta"></p>
                    <div class="facial-acciones">
                        <button type="button" class="btn btn-success" id="fcConfirmar">Sí, verificar identidad</button>
                        <button type="button" class="btn btn-secondary" id="fcDescartar">No es esa persona</button>
                    </div>
                </div>
                <div class="facial-acciones">
                    <button type="button" class="btn btn-primary" id="fcMarcar">Iniciar marcación</button>
                    <button type="button" class="btn btn-secondary" id="fcCambiar">Cambiar cámara</button>
                    <button type="button" class="btn btn-secondary" id="fcApagar">Apagar cámara</button>
                    <button type="button" class="btn btn-secondary" id="fcManual">Registrar manualmente</button>
                </div>
            </div>
            <aside class="card facial-resumen" aria-label="Resumen de marcaciones de hoy">
                <h3>Hoy en la obra</h3>
                <div class="facial-cifras" id="fcCifras"></div>
                <h4>Últimas marcaciones</h4>
                <ul class="facial-ultimas" id="fcUltimas"></ul>
            </aside>
        </div>`;
}

/**
 * Activa el panel dibujado con {@link plantillaMarcacion}.
 * @returns {{refrescar: Function}} refrescar(asistencias) repinta el resumen
 */
export function activarMarcacion({ api, esc, hoyIso, empleados, asistencias, esVistaActual,
                                   mostrarAlerta, alMarcar, irAManual }) {
    const $ = id => document.getElementById(id);
    const raiz = $('panelFacial');
    const camara = crearCamara({ raiz, esVigente: esVistaActual });
    const nombres = new Map(empleados.map(e => [e.idEmpleado, e.nombresApellidos]));
    let lista = asistencias;
    let candidato = null;
    let ocupado = false;

    const tipoElegido = () => raiz.querySelector('input[name="fcTipo"]:checked').value;

    function refrescar(nuevas = lista) {
        lista = nuevas;
        const idObra = Number($('fcObra').value);
        const hoy = lista.filter(a => a.idObra === idObra && a.fecha === hoyIso());
        const entradas = hoy.filter(a => a.horaEntrada).length;
        const salidas = hoy.filter(a => a.horaSalida).length;
        montarHtmlSeguro($('fcCifras'), [['Entradas', entradas], ['Salidas', salidas], ['En obra', Math.max(0, entradas - salidas)]]
            .map(([titulo, valor]) => `<div><strong>${valor}</strong><span>${titulo}</span></div>`).join(''));
        const marcas = hoy.flatMap(a => [
            a.horaEntrada && { a, tipo: 'Entrada', hora: a.horaEntrada, metodo: a.metodoEntrada },
            a.horaSalida && { a, tipo: 'Salida', hora: a.horaSalida, metodo: a.metodoSalida }
        ].filter(Boolean)).sort((x, y) => y.hora.localeCompare(x.hora)).slice(0, ULTIMAS_VISIBLES);
        montarHtmlSeguro($('fcUltimas'), marcas.map(m => `
            <li>
                <span><strong>${esc(nombres.get(m.a.idEmpleado) || `#${m.a.idEmpleado}`)}</strong><small>${m.tipo} · ${esc(m.hora.slice(0, 5))}</small></span>
                <span class="badge ${m.metodo === 'FACIAL' ? 'badge-ok' : 'badge-info'}">${m.metodo === 'FACIAL' ? 'Facial' : 'Manual'}</span>
            </li>`).join('') || '<li class="dash-empty">Sin marcaciones hoy.</li>');
    }

    function bloquear(valor) {
        ocupado = valor;
        for (const id of ['fcMarcar', 'fcCambiar', 'fcConfirmar', 'fcDescartar', 'fcObra']) $(id).disabled = valor;
        raiz.querySelectorAll('input[name="fcTipo"]').forEach(r => { r.disabled = valor; });
    }

    function ocultarConfirmacion() {
        candidato = null;
        $('fcConfirmacion').classList.add('hidden');
        $('fcMarcar').classList.remove('hidden');
    }

    async function marcar(idEmpleadoConfirmado) {
        if (ocupado) return;
        const idObra = Number($('fcObra').value);
        if (!idObra) {
            camara.estado('No hay una obra activa para marcar.', 'warning');
            return;
        }
        const tipo = tipoElegido();
        ocultarConfirmacion();
        bloquear(true);
        try {
            await camara.iniciar();
            camara.estado('Preparando el reto de prueba de vida…');
            // El reto se pide con la cámara ya abierta para no gastar sus 45 s en el permiso.
            const reto = await api('/api/asistencias/facial/retos', { method: 'POST' });
            const capturas = await camara.secuencia(reto.pasos, { limiteMs: VIGENCIA_RETO_MS });
            const cuerpo = { idReto: reto.idReto, idObra, tipo, capturas };
            if (idEmpleadoConfirmado) cuerpo.idEmpleadoConfirmado = idEmpleadoConfirmado;
            const resultado = await api('/api/asistencias/facial', { method: 'POST', body: cuerpo });
            await mostrarResultado(resultado, tipo);
        } catch (error) {
            // Apagar la cámara o pasar a manual ya dejó su propio mensaje.
            if (!esVistaActual() || error.message === 'Captura cancelada.') return;
            camara.reiniciarGuia();
            camara.estado(`${error.message} Puedes reintentar o registrar manualmente.`, 'error');
            $('fcMarcar').textContent = 'Reintentar';
        } finally {
            if (esVistaActual()) bloquear(false);
        }
    }

    async function mostrarResultado(resultado, tipo) {
        const persona = resultado.empleado?.nombresApellidos;
        $('fcMarcar').textContent = 'Iniciar marcación';
        if (resultado.asistencia) {
            const hora = tipo === 'ENTRADA' ? resultado.asistencia.horaEntrada : resultado.asistencia.horaSalida;
            const mensaje = `${tipo === 'ENTRADA' ? 'Entrada' : 'Salida'} registrada: ${persona} a las ${String(hora).slice(0, 5)}.`;
            camara.estado(mensaje, 'success');
            mostrarAlerta(mensaje);
            await alMarcar().catch(() => mostrarAlerta('Se marcó, pero no se pudo actualizar la tabla.', 'warning'));
        } else if (resultado.clasificacion === 'DUDOSO' && resultado.empleado) {
            candidato = resultado.empleado.idEmpleado;
            camara.estado('Coincidencia dudosa: confirma la identidad antes de marcar.', 'warning');
            $('fcPregunta').textContent = `¿La persona es ${persona} (${resultado.empleado.cargo})? Si confirmas, se repetirá la prueba solo contra su registro.`;
            $('fcConfirmacion').classList.remove('hidden');
            $('fcMarcar').classList.add('hidden');
        } else {
            camara.estado('Rostro no reconocido. Reintenta con mejor luz o registra manualmente.', 'error');
            $('fcMarcar').textContent = 'Reintentar';
        }
    }

    $('fcMarcar').onclick = () => marcar();
    $('fcConfirmar').onclick = () => marcar(candidato);
    $('fcDescartar').onclick = () => {
        ocultarConfirmacion();
        camara.reiniciarGuia();
        camara.estado('No se marcó nada. Reintenta o registra manualmente.', 'warning');
    };
    $('fcCambiar').onclick = async () => {
        try { await camara.cambiar(); } catch (error) { camara.estado(error.message, 'error'); }
    };
    $('fcApagar').onclick = () => {
        camara.detener();
        camara.reiniciarGuia();
        ocultarConfirmacion();
        camara.estado('Cámara apagada.');
    };
    $('fcManual').onclick = () => {
        $('fcApagar').onclick();
        irAManual(Number($('fcObra').value));
    };
    $('fcObra').onchange = () => { ocultarConfirmacion(); refrescar(); };
    refrescar();
    return { refrescar };
}
