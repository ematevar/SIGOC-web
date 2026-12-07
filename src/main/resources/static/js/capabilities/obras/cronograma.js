import {montarHtmlSeguro} from '../../core/dom-seguro.js?v=fase3';

const DIA = 86400000;
const formato = new Intl.DateTimeFormat('es-PE', {day: '2-digit', month: 'short', timeZone: 'UTC'});

export function diaCalendario(valor) {
    if (!/^\d{4}-\d{2}-\d{2}$/.test(valor ?? '')) return null;
    const tiempo = Date.parse(`${valor}T00:00:00Z`);
    return Number.isFinite(tiempo) && new Date(tiempo).toISOString().slice(0, 10) === valor
        ? tiempo / DIA : null;
}

/** Plazo y avance físico son magnitudes distintas: no se deduce avance esperado. */
export function construirCronograma(obra, partidas, avances, hoy) {
    const actual = diaCalendario(hoy);
    const ultimos = new Map();
    for (const avance of avances) {
        const fecha = diaCalendario(avance.fechaReporte);
        if (fecha === null || fecha > actual) continue;
        const previo = ultimos.get(avance.idPartida);
        if (!previo || fecha > previo.fecha || (fecha === previo.fecha && Number(avance.porcentajeAvance) > previo.porcentaje)) ultimos.set(avance.idPartida, {
            fecha, porcentaje: Math.min(100, Math.max(0, Number(avance.porcentajeAvance) || 0))
        });
    }
    const filas = partidas.map(p => {
        const inicio = diaCalendario(p.fechaInicioPlan), fin = diaCalendario(p.fechaFinPlan);
        const programada = inicio !== null && fin !== null && fin >= inicio;
        const avance = ultimos.get(p.idPartida)?.porcentaje ?? 0;
        let estado = 'Sin programar';
        if (programada) {
            if (avance >= 100) estado = 'Completada';
            else if (fin < actual) estado = 'Vencida';
            else if (fin - actual <= 7 && inicio <= actual) estado = 'Por vencer';
            else estado = inicio > actual ? 'Programada' : 'En ejecución';
        }
        return {...p, inicio, fin, programada, avance, estado};
    }).sort((a, b) => (a.inicio ?? Infinity) - (b.inicio ?? Infinity) || a.idPartida - b.idPartida);
    return {inicio: diaCalendario(obra.fechaInicioPlan), fin: diaCalendario(obra.fechaFinPlan), actual, filas};
}

function ejeTemporal(inicio, fin, escala) {
    const duracion = fin - inicio + 1;
    const marcas = [];
    if (escala === 'mes') {
        const fecha = new Date(inicio * DIA);
        fecha.setUTCDate(1);
        while (fecha.getTime() / DIA <= fin && marcas.length < 240) {
            const dia = fecha.getTime() / DIA;
            marcas.push({dia: Math.max(inicio, dia), texto: new Intl.DateTimeFormat('es-PE', {
                month: 'short', year: 'numeric', timeZone: 'UTC'
            }).format(fecha)});
            fecha.setUTCMonth(fecha.getUTCMonth() + 1);
        }
    } else {
        const salto = 7 * Math.max(1, Math.ceil(duracion / (7 * 104)));
        for (let dia = inicio; dia <= fin; dia += salto) marcas.push({dia, texto: formato.format(dia * DIA)});
    }
    return {marcas, ancho: Math.max(620, Math.min(6000, marcas.length * 100)), duracion};
}

export function crearVisorCronograma({contenedor, api, esc, hoyIso, sesion, esVistaActual, recargar, mostrarAlerta}) {
    let escala = 'mes', filtro = 'todas', version = 0;
    return function actualizar(obra, partidas, avances) {
        version++;
        const estaVersion = version;
        const modelo = construirCronograma(obra, partidas, avances, hoyIso());
        const editable = ['GERENTE', 'RESIDENTE'].includes(sesion.rol) && obra.operable;
        montarHtmlSeguro(contenedor, `
            <div class="gantt-heading">
                <div><h3 id="cronogramaTitulo">Cronograma de partidas</h3>
                <p class="gantt-description">${esc(obra.nombre)} · ${esc(obra.fechaInicioPlan)} al ${esc(obra.fechaFinPlan)}</p></div>
                <div class="gantt-controls">
                    <div><label for="ganttFiltro">Mostrar</label><select id="ganttFiltro">
                        <option value="todas">Todas las partidas</option><option value="Vencida">Vencidas</option>
                        <option value="Por vencer">Por vencer (7 días)</option><option value="Sin programar">Sin programar</option>
                        <option value="Completada">Completadas</option></select></div>
                    <div><label for="ganttEscala">Escala</label><select id="ganttEscala"><option value="mes">Meses</option><option value="semana">Semanas</option></select></div>
                    <button type="button" class="btn btn-secondary" id="ganttHoy">Ver hoy</button>
                </div>
            </div>
            <p class="gantt-note" id="ganttAyuda">Las barras muestran fechas planificadas. El porcentaje indica avance físico registrado; no representa tiempo transcurrido.</p>
            <div class="gantt-summary" id="ganttResumen"></div>
            <div id="ganttGrafico"></div>
            <form id="ganttFormulario" class="gantt-editor hidden" aria-labelledby="ganttEditarTitulo">
                <h4 id="ganttEditarTitulo">Programar partida</h4>
                <div class="form-grid"><div class="form-group"><label for="ganttInicio">Inicio planificado</label><input id="ganttInicio" type="date" required></div>
                <div class="form-group"><label for="ganttFin">Fin planificado</label><input id="ganttFin" type="date" required></div>
                <div class="gantt-actions"><button class="btn btn-primary" type="submit">Guardar fechas</button>
                <button class="btn btn-secondary" type="button" id="ganttCancelar">Cancelar</button></div></div>
                <p id="ganttError" class="gantt-error" role="alert"></p>
            </form>`);
        const buscar = id => contenedor.querySelector(`#${id}`);
        buscar('ganttEscala').value = escala;
        buscar('ganttFiltro').value = filtro;
        const programadas = modelo.filas.filter(p => p.programada).length;
        const vencidas = modelo.filas.filter(p => p.estado === 'Vencida').length;
        buscar('ganttResumen').textContent = `${partidas.length} ${partidas.length === 1 ? 'partida' : 'partidas'} · ${programadas} ${programadas === 1 ? 'programada' : 'programadas'} · ${vencidas} ${vencidas === 1 ? 'vencida' : 'vencidas'} · Hoy: ${hoyIso()}`;
        let seleccion = null;
        const formulario = buscar('ganttFormulario');
        const hoyEnRango = modelo.actual >= modelo.inicio && modelo.actual <= modelo.fin;
        buscar('ganttHoy').disabled = !hoyEnRango;
        buscar('ganttHoy').title = hoyEnRango ? 'Centrar la fecha de hoy en el cronograma' : 'Hoy está fuera del período de la obra';

        function dibujar() {
            const destino = buscar('ganttGrafico');
            if (modelo.inicio === null || modelo.fin === null || modelo.fin < modelo.inicio) {
                destino.textContent = 'La obra necesita un período válido para mostrar el cronograma.';
                return;
            }
            const filas = modelo.filas.filter(p => filtro === 'todas' || p.estado === filtro);
            if (!filas.length) {
                destino.textContent = partidas.length ? 'No hay partidas con este estado. Prueba otro filtro.' : 'Esta obra aún no tiene partidas. Regístralas en Partidas para programarlas aquí.';
                return;
            }
            const eje = ejeTemporal(modelo.inicio, modelo.fin, escala);
            const posicion = dia => (dia - modelo.inicio) / eje.duracion * 100;
            const hoy = hoyEnRango ? `<span class="gantt-today" style="left:${posicion(modelo.actual)}%" aria-hidden="true"></span>` : '';
            const marcas = eje.marcas.map(m => `<span class="gantt-tick" style="left:${posicion(m.dia)}%">${esc(m.texto)}</span>`).join('');
            montarHtmlSeguro(destino, `<div class="gantt-scroll" tabindex="0" role="region" aria-labelledby="cronogramaTitulo" aria-describedby="ganttAyuda">
                <table class="gantt-table"><caption class="gantt-caption">Planificación y avance físico por partida. Hoy: ${esc(hoyIso())}.</caption>
                <thead><tr><th scope="col">Partida / avance físico</th><th scope="col"><div class="gantt-axis" style="width:${eje.ancho}px">${marcas}${hoyEnRango ? `<span class="gantt-today-label" style="left:${posicion(modelo.actual)}%">Hoy</span>` : ''}</div></th></tr></thead>
                <tbody>${filas.map(p => {
                    const clase = p.estado === 'Vencida' ? 'late' : p.estado === 'Completada' ? 'done' : p.estado === 'Por vencer' ? 'soon' : 'planned';
                    const inicio = Math.max(modelo.inicio, p.inicio), fin = Math.min(modelo.fin, p.fin);
                    const barra = p.programada && inicio <= fin ? `<span class="gantt-bar gantt-bar--${clase}" style="left:${posicion(inicio)}%;width:${(fin - inicio + 1) / eje.duracion * 100}%" aria-hidden="true"></span>` : '';
                    return `<tr><th scope="row"><span class="gantt-name">${esc(p.nombre)}</span>
                        <span class="gantt-detail">${p.avance.toFixed(1)} % · ${esc(p.estado)}</span>
                        <span class="gantt-dates">${p.programada ? `${esc(p.fechaInicioPlan)} al ${esc(p.fechaFinPlan)}` : 'Sin fechas planificadas'}</span>
                        ${editable ? `<button type="button" class="gantt-edit" data-programar="${p.idPartida}" aria-label="Programar ${esc(p.nombre)}">${p.programada ? 'Editar fechas' : 'Programar'}</button>` : ''}</th>
                        <td><div class="gantt-track" style="width:${eje.ancho}px">${eje.marcas.map(m => `<span class="gantt-gridline" style="left:${posicion(m.dia)}%" aria-hidden="true"></span>`).join('')}${hoy}${barra}${!p.programada ? '<span class="gantt-unscheduled">Asigna fechas para ubicar esta partida</span>' : ''}</div></td></tr>`;
                }).join('')}</tbody></table></div>`);
            destino.querySelectorAll('[data-programar]').forEach(boton => boton.onclick = () => {
                seleccion = modelo.filas.find(p => String(p.idPartida) === boton.dataset.programar);
                formulario.classList.remove('hidden');
                buscar('ganttEditarTitulo').textContent = `Programar: ${seleccion.nombre}`;
                for (const [campo, valor] of [['ganttInicio', seleccion.fechaInicioPlan], ['ganttFin', seleccion.fechaFinPlan]]) {
                    buscar(campo).min = obra.fechaInicioPlan;
                    buscar(campo).max = obra.fechaFinPlan;
                    buscar(campo).value = valor ?? '';
                }
                buscar('ganttError').textContent = '';
                buscar('ganttInicio').focus();
            });
            buscar('ganttHoy').onclick = () => {
                const region = destino.querySelector('.gantt-scroll');
                const columnaFija = destino.querySelector('th').getBoundingClientRect().width;
                region.scrollLeft = posicion(modelo.actual) / 100 * eje.ancho - (region.clientWidth - columnaFija) / 2;
            };
        }
        buscar('ganttFiltro').onchange = e => {filtro = e.target.value; dibujar();};
        buscar('ganttEscala').onchange = e => {escala = e.target.value; dibujar();};
        buscar('ganttCancelar').onclick = () => {
            formulario.classList.add('hidden');
            buscar('ganttFiltro').focus();
        };
        formulario.onsubmit = async evento => {
            evento.preventDefault();
            const inicio = buscar('ganttInicio').value, fin = buscar('ganttFin').value;
            if (fin < inicio) {buscar('ganttError').textContent = 'El fin no puede ser anterior al inicio.'; return;}
            const botones = formulario.querySelectorAll('button');
            botones.forEach(b => b.disabled = true);
            try {
                await api(`/api/partidas/${seleccion.idPartida}/programacion`, {method: 'PUT', body: {idObra: obra.idObra, fechaInicioPlan: inicio, fechaFinPlan: fin}});
                if (!esVistaActual() || estaVersion !== version) return;
                mostrarAlerta('Programación guardada. El cambio quedó registrado en auditoría.');
                await recargar();
                if (esVistaActual()) (contenedor.querySelector(`[data-programar="${seleccion.idPartida}"]`) ?? buscar('ganttFiltro'))?.focus();
            } catch (error) {
                if (esVistaActual() && estaVersion === version) buscar('ganttError').textContent = error.message;
            } finally {botones.forEach(b => b.disabled = false);}
        };
        dibujar();
    };
}
