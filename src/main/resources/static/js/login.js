const captchaDisplay = document.getElementById('captchaDisplay');
const captchaInput = document.getElementById('captchaInput');
const btnRefresh = document.getElementById('btnRefreshCaptcha');
const loginForm = document.getElementById('loginForm');
const loginError = document.getElementById('loginError');

async function cargarCaptcha() {
    captchaDisplay.textContent = '...';
    try {
        const res = await fetch('/api/auth/captcha', { credentials: 'same-origin' });
        if (!res.ok) {
            throw new Error('HTTP ' + res.status);
        }
        const data = await res.json();
        if (data.imagenDataUri) {
            const imagen = document.createElement('img');
            const uri = data.imagenDataUri;
            if (typeof uri !== 'string' || uri.length > 131072
                    || !/^data:image\/png;base64,[A-Za-z0-9+/=]+$/.test(uri)) throw new Error('CAPTCHA inválido');
            const bytes = Uint8Array.from(atob(uri.slice('data:image/png;base64,'.length)), c => c.charCodeAt(0));
            const firma = [137, 80, 78, 71, 13, 10, 26, 10];
            if (!firma.every((b, i) => bytes[i] === b)) throw new Error('CAPTCHA inválido');
            // La URL procede de bytes PNG y tipo fijo; nunca se monta una URL del servidor.
            const url = URL.createObjectURL(new Blob([bytes], {type: 'image/png'}));
            const liberar = () => URL.revokeObjectURL(url);
            imagen.addEventListener('load', liberar, {once: true});
            imagen.addEventListener('error', liberar, {once: true});
            imagen.src = url;
            imagen.alt = 'Código CAPTCHA';
            Object.assign(imagen.style, {height:'2.875rem', maxWidth:'100%', width:'auto', objectFit:'contain', borderRadius:'6px', display:'block'});
            captchaDisplay.replaceChildren(imagen);
        } else {
            captchaDisplay.textContent = 'ERR';
        }
        captchaInput.value = '';
    } catch {
        captchaDisplay.textContent = 'ERR';
    }
}

btnRefresh.addEventListener('click', cargarCaptcha);

// El CAPTCHA es de un solo uso: un segundo envío (doble clic o doble Enter) sería rechazado
// y mostraría un error aunque el primero ya haya iniciado la sesión.
const btnLogin = document.getElementById('btnLogin');
let enviando = false;

function bloquearEnvio(activo) {
    enviando = activo;
    if (!btnLogin) return;
    btnLogin.disabled = activo;
    btnLogin.textContent = activo ? 'Ingresando…' : 'Ingresar al sistema';
}

// Al volver con el botón "atrás", el navegador restaura la página tal como quedó.
window.addEventListener?.('pageshow', e => {
    if (!e.persisted) return;
    bloquearEnvio(false);
    cargarCaptcha().catch(console.error);
});

loginForm.addEventListener('submit', async (e) => {
    e.preventDefault();
    if (enviando) return;
    bloquearEnvio(true);
    loginError.classList.add('hidden');
    const usuario = document.getElementById('username').value.trim();
    const clave = document.getElementById('password').value;
    const captcha = captchaInput.value.trim();

    try {
        const res = await fetch('/api/auth/login', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            credentials: 'same-origin',
            body: JSON.stringify({ usuario, clave, captcha })
        });
        if (!res.ok) {
            let msg = 'No se pudo iniciar sesión.';
            try {
                const err = await res.json();
                if (err.mensaje) msg = err.mensaje;
            } catch { /* ignore */ }
            loginError.textContent = msg;
            loginError.classList.remove('hidden');
            await cargarCaptcha();
            bloquearEnvio(false);
            return;
        }
        // Sigue bloqueado: la página siguiente todavía está cargando.
        window.location.href = new URLSearchParams(window.location.search).get('destino') === 'marcar-asistencia' ? '/marcar-asistencia' : '/';
    } catch {
        loginError.textContent = 'Error de conexión con el servidor.';
        loginError.classList.remove('hidden');
        bloquearEnvio(false);
    }
});

cargarCaptcha().catch(console.error);
