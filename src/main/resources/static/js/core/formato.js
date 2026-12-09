/** Formatos de presentación compartidos por las vistas (solo frontend). */
const numeros = new Map();

/** Número con separador de miles al estilo peruano: 11500 → 11,500.00 */
export function num(valor, decimales = 2) {
    if (valor === null || valor === undefined || valor === '') return '-';
    const n = Number(valor);
    if (!Number.isFinite(n)) return String(valor);
    if (!numeros.has(decimales)) {
        numeros.set(decimales, new Intl.NumberFormat('es-PE', {minimumFractionDigits: decimales, maximumFractionDigits: decimales}));
    }
    return numeros.get(decimales).format(n);
}

/** Cantidad sin decimales sobrantes: 720 → 720, 12.5 → 12.5, 11500 → 11,500 */
export function cantidad(valor) {
    if (valor === null || valor === undefined || valor === '') return '-';
    const n = Number(valor);
    if (!Number.isFinite(n)) return String(valor);
    return new Intl.NumberFormat('es-PE', {maximumFractionDigits: 2}).format(n);
}

export const soles = valor => `S/ ${num(valor, 2)}`;

/** Fecha ISO (2026-12-09) en formato peruano (09/12/2026). */
export function fecha(iso) {
    if (!iso) return '-';
    const m = /^(\d{4})-(\d{2})-(\d{2})/.exec(String(iso));
    return m ? `${m[3]}/${m[2]}/${m[1]}` : String(iso);
}

/** Filas de una tabla o, si no hay datos, una fila con un mensaje claro. */
export function filasOVacio(lista, fila, columnas, mensaje = 'Aún no hay registros.') {
    if (!lista || lista.length === 0) {
        return `<tr class="fila-vacia"><td colspan="${columnas}">${mensaje}</td></tr>`;
    }
    return lista.map(fila).join('');
}

/** Texto recortado con el nombre completo al pasar el mouse. */
export function recortado(texto, esc, max = 28) {
    const t = String(texto ?? '');
    const corto = t.length > max ? `${t.slice(0, max - 1)}…` : t;
    return `<span title="${esc(t)}">${esc(corto)}</span>`;
}
