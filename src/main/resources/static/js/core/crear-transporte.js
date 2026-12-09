/** Transporte HTTP configurable, sin referencias a DOM ni sesion global. */
export function crearApi({fetchImpl,leerCsrf=()=>'',sesionExpirada=()=>{}}){
let expirada=false;
return async function api(url, options = {}) {
    const opts = { credentials: 'same-origin', ...options };
    const headers = { ...(opts.headers || {}) };
    const method = (opts.method || 'GET').toUpperCase();
    if (!['GET', 'HEAD', 'OPTIONS'].includes(method) && leerCsrf()) {
        headers['X-CSRF-TOKEN'] = leerCsrf();
    }
    // FormData viaja tal cual: el navegador pone el Content-Type con su separador.
    if (opts.body && typeof opts.body !== 'string' && !(globalThis.FormData && opts.body instanceof globalThis.FormData)) {
        headers['Content-Type'] = 'application/json';
        opts.body = JSON.stringify(opts.body);
    }
    opts.headers = headers;
    let res;
    try {
        res = await fetchImpl(url, opts);
    } catch {
        // Sin red o servidor caido: nunca mostrar el error tecnico del navegador.
        throw new Error('No se pudo conectar con el servidor. Revisa tu conexión e inténtalo de nuevo.');
    }
    if (res.status === 401) {
        if (!expirada) { expirada=true; sesionExpirada(); }
        throw new Error('Sesión expirada.');
    }
    if (res.status === 204) return null;
    let text = '';
    try { text = await res.text(); } catch { /* cuerpo interrumpido: se usa el mensaje de respaldo */ }
    let json = null;
    try { json = text ? JSON.parse(text) : null; } catch { /* ignore */ }
    if (!res.ok) {
        const respaldo = [502, 503, 504].includes(res.status)
            ? `El servicio no está disponible en este momento (Error HTTP ${res.status}). Inténtalo de nuevo en unos segundos.`
            : res.status >= 500
                ? `No se pudo completar la operación (Error HTTP ${res.status}). Inténtalo de nuevo.`
                : `Error HTTP ${res.status}`;
        const msg = (json && (json.mensaje || json.message)) || respaldo;
        throw new Error(msg);
    }
    return json;
}
;
}
