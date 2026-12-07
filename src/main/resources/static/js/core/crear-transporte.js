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
    const res = await fetchImpl(url, opts);
    if (res.status === 401) {
        if (!expirada) { expirada=true; sesionExpirada(); }
        throw new Error('Sesión expirada.');
    }
    if (res.status === 204) return null;
    const text = await res.text();
    let json = null;
    try { json = text ? JSON.parse(text) : null; } catch { /* ignore */ }
    if (!res.ok) {
        const msg = (json && (json.mensaje || json.message)) || `Error HTTP ${res.status}`;
        throw new Error(msg);
    }
    return json;
}
;
}
