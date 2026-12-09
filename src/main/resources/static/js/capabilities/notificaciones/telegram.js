// Vinculacion de la cuenta propia con Telegram. El servidor decide el destinatario por la sesion.
export function iniciarAvisosTelegram({api, documento, alAbrir, puedeEnviarAlertas = false}) {
    const el = id => documento.getElementById(id);
    if (!el('btnAvisos')) return;
    const mostrar = (id, visible) => el(id).classList.toggle('hidden', !visible);
    // Estado con semáforo: cargando, correcto, advertencia o error.
    const decir = (texto, tipo = '') => {
        el('avisosEstado').textContent = texto;
        el('avisosEstado').className = `avisos-estado ${tipo}`.trim();
    };

    function ocultarAcciones() {
        for (const id of ['avisosEnlace', 'btnAvisosVincular', 'btnAvisosComprobar', 'btnAvisosPrueba', 'btnAvisosQuitar', 'btnAvisosAlertas']) {
            mostrar(id, false);
        }
        el('avisosEnlace').removeAttribute('href');
    }

    async function refrescar() {
        ocultarAcciones();
        decir('Consultando...', 'is-cargando');
        const estado = await api('/api/notificaciones/vinculo');
        if (!estado.disponible) {
            decir('Los avisos por Telegram no están configurados en este servidor.', 'is-alerta');
            return;
        }
        decir(estado.vinculado
            ? 'Tu cuenta está vinculada. Recibirás los avisos que correspondan a tu rol.'
            : 'Tu cuenta aún no está vinculada con Telegram.', estado.vinculado ? 'is-ok' : '');
        mostrar('btnAvisosVincular', !estado.vinculado);
        mostrar('btnAvisosPrueba', estado.vinculado);
        mostrar('btnAvisosQuitar', estado.vinculado);
        mostrar('btnAvisosAlertas', puedeEnviarAlertas);
    }

    // Evita dobles clics mientras responde el servidor y muestra el error sin cerrar el modal.
    const intentar = (accion, idBoton) => async () => {
        const boton = idBoton ? el(idBoton) : null;
        if (boton?.disabled) return;
        if (boton) boton.disabled = true;
        try {
            await accion();
        } catch (error) {
            decir(error.message, 'is-error');
        } finally {
            if (boton) boton.disabled = false;
        }
    };

    el('btnAvisos').onclick = intentar(async () => {
        alAbrir?.();
        mostrar('modalAvisos', true);
        await refrescar();
    });
    el('btnAvisosCerrar').onclick = () => {
        ocultarAcciones();
        mostrar('modalAvisos', false);
    };
    el('btnAvisosVincular').onclick = intentar(async () => {
        const enlace = await api('/api/notificaciones/vinculo', {method: 'POST'});
        if (!String(enlace.url).startsWith('https://t.me/')) throw new Error('El enlace recibido no es válido.');
        ocultarAcciones();
        el('avisosEnlace').setAttribute('href', enlace.url);
        mostrar('avisosEnlace', true);
        mostrar('btnAvisosComprobar', true);
        decir('Abre el enlace, pulsa Iniciar en Telegram y luego comprueba. Vence en 10 minutos y no lo compartas.', 'is-alerta');
    }, 'btnAvisosVincular');
    el('btnAvisosComprobar').onclick = intentar(refrescar, 'btnAvisosComprobar');
    el('btnAvisosPrueba').onclick = intentar(async () => {
        const resultado = await api('/api/notificaciones/vinculo/prueba', {method: 'POST'});
        decir(resultado.enviado ? 'Mensaje de prueba en camino: revisa Telegram en tu celular o computadora.' : 'No se pudo encolar el mensaje de prueba.',
            resultado.enviado ? 'is-ok' : 'is-error');
    }, 'btnAvisosPrueba');
    el('btnAvisosAlertas').onclick = intentar(async () => {
        decir('Enviando alertas...', 'is-cargando');
        const {encolados} = await api('/api/notificaciones/alertas', {method: 'POST'});
        decir(encolados > 0 ? `${encolados} aviso(s) en camino por Telegram.`
            : 'No se envió nada: no hay alertas vigentes, ya se enviaron hace menos de un minuto o ningún destinatario vinculó Telegram.',
        encolados > 0 ? 'is-ok' : 'is-alerta');
    }, 'btnAvisosAlertas');
    el('btnAvisosQuitar').onclick = intentar(async () => {
        await api('/api/notificaciones/vinculo', {method: 'DELETE'});
        await refrescar();
    }, 'btnAvisosQuitar');
}
