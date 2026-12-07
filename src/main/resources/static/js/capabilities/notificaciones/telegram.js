// Vinculacion de la cuenta propia con Telegram. El servidor decide el destinatario por la sesion.
export function iniciarAvisosTelegram({api, documento, alAbrir}) {
    const el = id => documento.getElementById(id);
    if (!el('btnAvisos')) return;
    const mostrar = (id, visible) => el(id).classList.toggle('hidden', !visible);
    const decir = texto => { el('avisosEstado').textContent = texto; };

    function ocultarAcciones() {
        for (const id of ['avisosEnlace', 'btnAvisosVincular', 'btnAvisosComprobar', 'btnAvisosPrueba', 'btnAvisosQuitar']) {
            mostrar(id, false);
        }
        el('avisosEnlace').removeAttribute('href');
    }

    async function refrescar() {
        ocultarAcciones();
        decir('Consultando...');
        const estado = await api('/api/notificaciones/vinculo');
        if (!estado.disponible) {
            decir('Los avisos por Telegram no están configurados en este servidor.');
            return;
        }
        decir(estado.vinculado
            ? 'Tu cuenta está vinculada. Recibirás los avisos que correspondan a tu rol.'
            : 'Tu cuenta aún no está vinculada con Telegram.');
        mostrar('btnAvisosVincular', !estado.vinculado);
        mostrar('btnAvisosPrueba', estado.vinculado);
        mostrar('btnAvisosQuitar', estado.vinculado);
    }

    const intentar = accion => async () => {
        try {
            await accion();
        } catch (error) {
            decir(error.message);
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
        decir('Abre el enlace, pulsa Iniciar en Telegram y luego comprueba. Vence en 10 minutos y no lo compartas.');
    });
    el('btnAvisosComprobar').onclick = intentar(refrescar);
    el('btnAvisosPrueba').onclick = intentar(async () => {
        const resultado = await api('/api/notificaciones/vinculo/prueba', {method: 'POST'});
        decir(resultado.enviado ? 'Mensaje de prueba en camino.' : 'No se pudo encolar el mensaje de prueba.');
    });
    el('btnAvisosQuitar').onclick = intentar(async () => {
        await api('/api/notificaciones/vinculo', {method: 'DELETE'});
        await refrescar();
    });
}
