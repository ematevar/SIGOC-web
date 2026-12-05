// Tarjeta de reportes inteligentes. Todo lo recibido se escribe como texto, nunca como HTML.
export function montarReportesInteligentes({api, documento, mostrarAlerta, descargar}) {
    const el = id => documento.getElementById(id);
    if (!el('riGenerar')) return;

    const crear = (etiqueta, texto) => {
        const nodo = documento.createElement(etiqueta);
        nodo.textContent = texto;
        return nodo;
    };
    const fila = (celdas, etiqueta) => {
        const tr = documento.createElement('tr');
        tr.append(...celdas.map(c => crear(etiqueta, String(c))));
        return tr;
    };

    el('riGenerar').onclick = async () => {
        el('riGenerar').disabled = true;
        el('riEstado').textContent = 'Calculando...';
        el('riNotas').replaceChildren();
        el('riTabla').replaceChildren();
        try {
            const {reporte, notas} = await api(`/api/reportes-inteligentes?tipo=${encodeURIComponent(el('riTipo').value)}`);
            el('riEstado').textContent = reporte.filas.length ? reporte.titulo : `${reporte.titulo}: sin casos que mostrar.`;
            el('riNotas').append(...notas.map(n => crear('li', n)));
            const cabecera = documento.createElement('thead');
            cabecera.append(fila(reporte.columnas, 'th'));
            const cuerpo = documento.createElement('tbody');
            cuerpo.append(...reporte.filas.map(f => fila(f, 'td')));
            el('riTabla').append(cabecera, cuerpo);
        } catch (error) {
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
