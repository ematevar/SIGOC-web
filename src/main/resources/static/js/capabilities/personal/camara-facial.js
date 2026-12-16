import {montarHtmlSeguro} from '../../core/dom-seguro.js?v=fase3';
/** Cámara web y guía visual de la prueba de vida. No toca el DOM ni la cámara al importarse. */

export const VIGENCIA_RETO_MS = 45000;
const LADO_MAXIMO = 640;
const BYTES_MAXIMOS = 250 * 1024;
const PAUSA_PREPARACION_MS = 900;
const PAUSA_ENTRE_TOMAS_MS = 350;

// "Izquierda" y "derecha" son siempre las del trabajador, igual que en el servidor.
export const PASOS = {
    FRENTE: { titulo: 'De frente', instruccion: 'Mira de frente a la cámara', flecha: '●' },
    GIRO_IZQUIERDA: { titulo: 'Izquierda', instruccion: 'Gira la cabeza hacia TU izquierda, sin ponerte de perfil', flecha: '←' },
    GIRO_DERECHA: { titulo: 'Derecha', instruccion: 'Gira la cabeza hacia TU derecha, sin ponerte de perfil', flecha: '→' },
    INCLINAR_ARRIBA: { titulo: 'Arriba', instruccion: 'Levanta un poco el mentón', flecha: '↑' }
};

export function plantillaCamara() {
    return `
        <div class="cam" data-cam>
            <div class="cam-view" data-cam-view>
                <video data-cam-video playsinline muted aria-label="Vista previa de la cámara"></video>
                <div class="cam-ovalo" aria-hidden="true"></div>
                <div class="cam-flecha hidden" data-cam-flecha aria-hidden="true"></div>
                <div class="cam-cuenta hidden" data-cam-cuenta aria-hidden="true"></div>
                <div class="cam-apagada" data-cam-apagada>Cámara apagada</div>
            </div>
            <ol class="cam-pasos" data-cam-pasos></ol>
            <div class="cam-tiempo hidden" data-cam-tiempo>
                <div class="progress-track"><div class="progress-fill" data-cam-barra></div></div>
                <span data-cam-segundos></span>
            </div>
            <div class="alert alert-info cam-estado" data-cam-estado role="status" aria-live="polite">Coloca el rostro dentro del óvalo, con buena luz y sin gorra ni lentes oscuros.</div>
        </div>`;
}

function mensajeDeCamara(error) {
    if (error?.name === 'NotAllowedError') return 'El navegador bloqueó la cámara. Concede el permiso o usa el registro manual.';
    if (error?.name === 'NotFoundError' || error?.name === 'OverconstrainedError') return 'No se encontró ninguna cámara en este equipo.';
    if (error?.name === 'NotReadableError') return 'La cámara está siendo usada por otra aplicación.';
    return 'No se pudo abrir la cámara.';
}

const esperar = ms => new Promise(resolve => setTimeout(resolve, ms));

/**
 * Controla una cámara dibujada con {@link plantillaCamara}. Se apaga sola si el panel sale del
 * documento o si la vista que lo creó deja de ser la actual.
 */
export function crearCamara({ raiz, esVigente = () => true }) {
    const q = nombre => raiz.querySelector(`[data-cam-${nombre}]`);
    const vista = q('view');
    const video = q('video');
    let flujo = null;
    let orientacion = 'user';
    let vigilante = null;
    let turno = 0;
    let apertura = null;

    function estado(texto, tipo = 'info') {
        const caja = q('estado');
        caja.className = `alert alert-${tipo} cam-estado`;
        caja.textContent = texto;
    }

    function limpiarGuia() {
        q('flecha').classList.add('hidden');
        q('cuenta').classList.add('hidden');
        q('tiempo').classList.add('hidden');
    }

    function detener() {
        turno++;
        apertura = null;
        if (vigilante) clearInterval(vigilante);
        vigilante = null;
        flujo?.getTracks().forEach(pista => pista.stop());
        flujo = null;
        video.srcObject = null;
        q('apagada').classList.remove('hidden');
        limpiarGuia();
    }

    /** Las llamadas simultáneas comparten una sola petición de permiso. */
    function iniciar() {
        if (!apertura) {
            const intento = abrir().catch(error => {
                if (apertura === intento) apertura = null;
                throw error;
            });
            apertura = intento;
        }
        return apertura;
    }

    async function abrir() {
        if (!navigator.mediaDevices?.getUserMedia) {
            throw new Error('Este navegador no permite usar la cámara (requiere HTTPS o localhost). Usa el registro manual.');
        }
        const actual = ++turno;
        let nuevo;
        try {
            nuevo = await navigator.mediaDevices.getUserMedia({
                audio: false,
                video: { facingMode: orientacion, width: { ideal: 1280 }, height: { ideal: 720 } }
            });
        } catch (error) {
            throw new Error(mensajeDeCamara(error));
        }
        if (actual !== turno || !raiz.isConnected || !esVigente()) {
            nuevo.getTracks().forEach(pista => pista.stop());
            throw new Error('Captura cancelada.');
        }
        flujo = nuevo;
        video.srcObject = flujo;
        await video.play();
        if (!video.videoWidth) {
            await new Promise(resolve => video.addEventListener('loadedmetadata', resolve, { once: true }));
        }
        // Solo la cámara frontal se muestra como espejo; las capturas nunca se espejan.
        vista.classList.toggle('is-espejo', orientacion === 'user');
        q('apagada').classList.add('hidden');
        vigilante = setInterval(() => { if (!raiz.isConnected || !esVigente()) detener(); }, 500);
    }

    async function cambiar() {
        orientacion = orientacion === 'user' ? 'environment' : 'user';
        detener();
        await iniciar();
    }

    /** JPEG del recorte central que se ve en pantalla, sin espejar y dentro del límite del servidor. */
    function capturar() {
        const ancho = video.videoWidth;
        const alto = video.videoHeight;
        const proporcion = (vista.clientWidth || ancho) / (vista.clientHeight || alto);
        const recorteAncho = Math.min(ancho, alto * proporcion);
        const recorteAlto = Math.min(alto, ancho / proporcion);
        const escala = Math.min(1, LADO_MAXIMO / Math.max(recorteAncho, recorteAlto));
        const lienzo = document.createElement('canvas');
        lienzo.width = Math.round(recorteAncho * escala);
        lienzo.height = Math.round(recorteAlto * escala);
        lienzo.getContext('2d').drawImage(video, (ancho - recorteAncho) / 2, (alto - recorteAlto) / 2,
            recorteAncho, recorteAlto, 0, 0, lienzo.width, lienzo.height);
        let calidad = 0.88;
        let imagen = lienzo.toDataURL('image/jpeg', calidad);
        while (imagen.length * 0.75 > BYTES_MAXIMOS && calidad > 0.4) {
            calidad -= 0.12;
            imagen = lienzo.toDataURL('image/jpeg', calidad);
        }
        return imagen;
    }

    function pintarPasos(pasos, actual) {
        montarHtmlSeguro(q('pasos'), pasos.map((paso, i) =>
            `<li class="${i < actual ? 'is-hecho' : i === actual ? 'is-actual' : ''}">${i < actual ? '✓' : i + 1}. ${PASOS[paso].titulo}</li>`
        ).join(''));
    }

    /**
     * Guía los pasos en orden y devuelve las capturas.
     * @param tomas número de fotogramas por paso
     * @param limiteMs tiempo total disponible; sin él no hay temporizador
     */
    async function secuencia(pasos, { tomas = () => 2, limiteMs = 0 } = {}) {
        await iniciar();
        const actual = turno;
        const limite = limiteMs ? Date.now() + limiteMs : 0;
        const capturas = [];
        const comprobar = () => {
            if (actual !== turno || !raiz.isConnected || !esVigente()) throw new Error('Captura cancelada.');
            if (limite && Date.now() >= limite) throw new Error('Se agotó el tiempo del reto. Vuelve a intentarlo.');
        };
        const reloj = () => {
            if (!limite) return;
            const resta = Math.max(0, limite - Date.now());
            q('segundos').textContent = `${Math.ceil(resta / 1000)} s`;
            q('barra').style.width = `${(resta / limiteMs) * 100}%`;
        };
        q('tiempo').classList.toggle('hidden', !limite);
        reloj();
        const intervalo = setInterval(reloj, 250);
        try {
            for (let i = 0; i < pasos.length; i++) {
                const paso = PASOS[pasos[i]];
                if (!paso) throw new Error('El servidor pidió un movimiento desconocido.');
                pintarPasos(pasos, i);
                estado(`Paso ${i + 1} de ${pasos.length}: ${paso.instruccion}.`);
                const flecha = q('flecha');
                // En la cámara trasera la persona está de frente: su izquierda queda a la derecha de la pantalla.
                flecha.textContent = orientacion === 'user' ? paso.flecha
                    : ({ '←': '→', '→': '←' })[paso.flecha] || paso.flecha;
                flecha.classList.remove('hidden');
                const cuenta = q('cuenta');
                cuenta.classList.remove('hidden');
                for (let n = 3; n > 0; n--) {
                    cuenta.textContent = String(n);
                    await esperar(PAUSA_PREPARACION_MS);
                    comprobar();
                }
                cuenta.textContent = 'Mantén';
                for (let toma = 0; toma < tomas(pasos[i]); toma++) {
                    await esperar(PAUSA_ENTRE_TOMAS_MS);
                    comprobar();
                    capturas.push({ paso: pasos[i], imagenBase64: capturar() });
                }
            }
            pintarPasos(pasos, pasos.length);
            estado('Capturas listas. Verificando…');
            return capturas;
        } finally {
            clearInterval(intervalo);
            limpiarGuia();
        }
    }

    function reiniciarGuia() {
        montarHtmlSeguro(q('pasos'), '');
        limpiarGuia();
    }

    return { iniciar, detener, cambiar, secuencia, estado, reiniciarGuia };
}
