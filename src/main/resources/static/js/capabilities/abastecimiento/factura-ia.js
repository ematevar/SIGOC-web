/** Carga en el formulario de compra la propuesta leída por IA. No envía ni registra nada. */
export const BYTES_MAXIMOS = 2 * 1024 * 1024;

/** Reduce fotos grandes en el navegador; los PDF se envían tal cual o se rechazan. */
export const TIPOS_ADMITIDOS = ['image/jpeg', 'image/png', 'image/webp', 'application/pdf'];

export async function prepararArchivo(archivo) {
    if (!TIPOS_ADMITIDOS.includes(archivo.type)) throw new Error('Formato no admitido. Usa una foto JPG, PNG o WEBP, o un PDF.');
    if (!archivo.size) throw new Error('El archivo está vacío. Elige otra foto o PDF.');
    if (archivo.size <= BYTES_MAXIMOS) return archivo;
    if (!archivo.type.startsWith('image/')) throw new Error('El PDF supera los 2 MB.');
    const imagen = await createImageBitmap(archivo);
    // Se conserva resolución suficiente para leer el texto y el QR de SUNAT.
    for (const [lado, calidad] of [[2400, 0.85], [2000, 0.8], [1600, 0.75]]) {
        const escala = Math.min(1, lado / Math.max(imagen.width, imagen.height));
        const lienzo = document.createElement('canvas');
        lienzo.width = Math.round(imagen.width * escala);
        lienzo.height = Math.round(imagen.height * escala);
        lienzo.getContext('2d').drawImage(imagen, 0, 0, lienzo.width, lienzo.height);
        const reducido = await new Promise(resolver => lienzo.toBlob(resolver, 'image/jpeg', calidad));
        if (reducido && reducido.size <= BYTES_MAXIMOS) return new File([reducido], 'factura.jpg', {type: 'image/jpeg'});
    }
    throw new Error('No se pudo reducir la foto a 2 MB. Tómala con menor resolución.');
}

/** Selecciona el valor sugerido o, si no lo hay, obliga a elegir con una opción vacía. */
function elegir(documento, select, valor, textoVacio) {
    select.querySelector('option[value=""]')?.remove();
    if (valor === null || valor === undefined) {
        const vacia = documento.createElement('option');
        vacia.value = '';
        vacia.textContent = textoVacio;
        select.prepend(vacia);
        select.required = true;
        select.value = '';
    } else {
        select.value = String(valor);
    }
}

export const aplicarPropuesta = {
    fila(tr, item, documento) {
        const material = tr.querySelector('.ci-mat');
        elegir(documento, material, item.idMaterial, '— elegir material —');
        material.onchange?.();
        tr.querySelector('.ci-cant').value = item.cantidad ?? '';
        tr.querySelector('.ci-precio').value = item.precioUnitario ?? '';
        const leido = documento.createElement('small');
        leido.textContent = `Factura: ${item.descripcion ?? 'sin descripción'}${item.unidad ? ` (${item.unidad})` : ''}`;
        material.parentElement.appendChild(leido);
    },
    formulario(propuesta, documento, tbItems, agregarFila) {
        const campo = id => documento.getElementById(id);
        elegir(documento, campo('coProv'), propuesta.idProveedor, '— elegir proveedor —');
        if (propuesta.tipoComprobante) campo('coTipo').value = propuesta.tipoComprobante;
        campo('coNum').value = propuesta.numeroComprobante ?? '';
        if (propuesta.fechaCompra) campo('coFecha').value = propuesta.fechaCompra;
        if (propuesta.items.length) {
            tbItems.replaceChildren();
            propuesta.items.forEach(item => agregarFila(item));
        }
        const qr = {COINCIDE: 'El QR de SUNAT coincide con lo leído.', NO_COINCIDE: 'El QR de SUNAT NO coincide con lo leído.'}[propuesta.verificacionQr];
        const avisos = [qr, ...propuesta.advertencias].filter(Boolean);
        const caja = campo('coAvisosIa');
        // Texto plano: el contenido procede del documento leído y nunca se interpreta como HTML.
        caja.replaceChildren(...avisos.map(aviso => {
            const linea = documento.createElement('div');
            linea.textContent = aviso;
            return linea;
        }));
        caja.classList.toggle('hidden', avisos.length === 0);
        // Semáforo: discrepancia con el QR de SUNAT en rojo, QR conforme sin advertencias en verde, resto en ámbar.
        const discrepancia = propuesta.verificacionQr === 'NO_COINCIDE';
        const conforme = propuesta.verificacionQr === 'COINCIDE' && propuesta.advertencias.length === 0;
        caja.classList.toggle('alert-error', discrepancia);
        caja.classList.toggle('alert-success', conforme);
        caja.classList.toggle('alert-warning', !discrepancia && !conforme);
    },
};
