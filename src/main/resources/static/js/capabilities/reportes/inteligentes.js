// Tarjeta de reportes inteligentes. Todo lo recibido se escribe como texto, nunca como HTML.
export function montarReportesInteligentes({api, documento, mostrarAlerta, descargar}) {
    const el = id => documento.getElementById(id);
    if (!el('riGenerar')) return;

    const crear = (etiqueta, texto) => {
        const nodo = documento.createElement(etiqueta);
        nodo.textContent = texto;
        return nodo;
    };
    // Semáforo de lectura rápida: rojo crítico, ámbar preventivo, verde estable.
    const NIVELES = {'Alto': 'nivel-critico', 'Déficit': 'nivel-critico', 'Comprar de inmediato': 'nivel-critico',
        'Medio': 'nivel-alerta', 'Programar compra': 'nivel-alerta', 'Vigilar': 'nivel-alerta', 'Sin resultado': 'nivel-alerta',
        'Bajo': 'nivel-ok', 'Stock suficiente': 'nivel-ok'};
    const fila = (celdas, etiqueta) => {
        const tr = documento.createElement('tr');
        tr.append(...celdas.map(c => {
            const celda = crear(etiqueta, String(c));
            if (etiqueta === 'td' && NIVELES[String(c)]) celda.className = `nivel ${NIVELES[String(c)]}`;
            return celda;
        }));
        return tr;
    };

    el('riGenerar').onclick = async () => {
        el('riGenerar').disabled = true;
        el('riEstado').className = 'ri-estado is-cargando';
        el('riEstado').textContent = 'Analizando datos con los modelos (y el clima de Open-Meteo, si aplica)…';
        el('riNotas').replaceChildren();
        el('riTabla').replaceChildren();
        try {
            const {reporte, notas} = await api(`/api/reportes-inteligentes?tipo=${encodeURIComponent(el('riTipo').value)}`);
            el('riEstado').className = reporte.filas.length ? 'ri-estado' : 'ri-estado is-vacio';
            el('riEstado').textContent = reporte.filas.length ? reporte.titulo
                : `${reporte.titulo}: no hay casos que mostrar con los datos actuales. Revisa las notas para saber qué falta.`;
            el('riNotas').append(...notas.map(n => crear('li', n)));
            const cabecera = documento.createElement('thead');
            cabecera.append(fila(reporte.columnas, 'th'));
            const cuerpo = documento.createElement('tbody');
            cuerpo.append(...reporte.filas.map(f => fila(f, 'td')));
            el('riTabla').append(cabecera, cuerpo);
        } catch (error) {
            el('riEstado').className = 'ri-estado';
            el('riEstado').textContent = '';
            mostrarAlerta(error.message, 'error');
        } finally {
            el('riGenerar').disabled = false;
        }
    };
    for (const formato of ['PDF', 'XLSX', 'CSV']) {
        el(`ri${formato}`).onclick = () => descargar(
            `/api/reportes-inteligentes/exportar?${new URLSearchParams({tipo: el('riTipo').value, formato})}`);
    }
}
