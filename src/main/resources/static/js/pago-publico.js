(function () {
    const codigoPago = window.__CODIGO_PAGO__ || window.location.pathname.split('/').pop();
    const pubAlerta = document.getElementById('pubAlerta');
    const pubCargando = document.getElementById('pubCargando');
    const pubDetalle = document.getElementById('pubDetalle');
    const pubMetodosCard = document.getElementById('pubMetodosCard');
    const pubReciboCard = document.getElementById('pubReciboCard');
    const btnPdfPublico = document.getElementById('btnPdfPublico');

    function mostrarMensaje(texto, tipo = 'ok') {
        pubAlerta.textContent = texto;
        pubAlerta.className = 'alert ' + (tipo === 'error' ? 'alert-error' : tipo === 'warning' ? 'alert-warning' : 'alert-ok');
        pubAlerta.classList.remove('hidden');
    }

    async function fetchJson(url, opts = {}) {
        const res = await fetch(url, {
            method: opts.method || 'GET',
            headers: opts.body ? { 'Content-Type': 'application/json' } : {},
            body: opts.body ? JSON.stringify(opts.body) : undefined
        });
        const data = await res.json().catch(() => ({}));
        if (!res.ok) {
            throw new Error(data.mensaje || data.error || 'No se pudo procesar la solicitud.');
        }
        return data;
    }

    function mostrarRecibo(pago) {
        pubMetodosCard.classList.add('hidden');
        pubReciboCard.classList.remove('hidden');
        const cont = document.getElementById('pubReciboContenido');
        cont.replaceChildren();

        const grid = document.createElement('div');
        grid.className = 'kv-grid';

        const items = [
            ['Código de Operación', String(pago.codigoOperacion || '')],
            ['Pasarela / Método', `${pago.pasarela || ''} (${pago.metodoPago || ''})`],
            ['Importe Aprobado', `S/ ${Number(pago.monto || 0).toFixed(2)}`],
            ['Ingreso Contable', `#${pago.idIngresoGenerado || '-'}`]
        ];

        items.forEach(([lbl, val]) => {
            const item = document.createElement('div');
            item.className = 'kv-item';
            const sm = document.createElement('small');
            sm.textContent = lbl;
            const st = document.createElement('strong');
            st.textContent = val;
            item.appendChild(sm);
            item.appendChild(st);
            grid.appendChild(item);
        });

        const p = document.createElement('p');
        p.textContent = 'El comprobante y su valorización han quedado conciliados automáticamente en SIGOC Web.';
        cont.appendChild(grid);
        cont.appendChild(p);
    }

    function bloquearCapturaPendiente(detalle) {
        if (String(detalle.estado || '').trim().toUpperCase() !== 'PENDIENTE_CAPTURA') return false;
        pubMetodosCard.classList.add('hidden');
        mostrarMensaje('Existe una captura pendiente de resolución supervisada. No realices otro pago; contacta con el área contable.', 'warning');
        return true;
    }

    async function cargarDetalle() {
        try {
            const d = await fetchJson(`/api/public/pagos/${encodeURIComponent(codigoPago)}`);
            pubCargando.classList.add('hidden');
            pubDetalle.classList.remove('hidden');
            btnPdfPublico.href = `/api/public/pagos/${encodeURIComponent(codigoPago)}/pdf`;
            btnPdfPublico.classList.remove('hidden');

            document.getElementById('pubSerie').textContent = d.serieNumero;
            document.getElementById('pubEstado').textContent = d.estado;
            document.getElementById('pubObra').textContent = d.nombreObra;
            document.getElementById('pubCliente').textContent = d.clienteNombre;
            document.getElementById('pubVal').textContent = `N° ${d.numeroValorizacion} · ${d.periodoValorizacion} (${Number(d.porcentajeAvancePeriodo).toFixed(2)}%)`;
            document.getElementById('pubDesglose').textContent = `S/ ${Number(d.subtotal).toFixed(2)} + IGV S/ ${Number(d.igv).toFixed(2)}`;
            document.getElementById('pubTotalPen').textContent = `S/ ${Number(d.totalPen).toFixed(2)}`;
            document.getElementById('pubTotalUsd').textContent = `$ ${Number(d.montoUsdEstimado).toFixed(2)} USD (T.C. ${Number(d.tipoCambioUsdPen).toFixed(4)})`;
            document.getElementById('pubVence').textContent = d.venceEl ? d.venceEl.replace('T', ' ').slice(0, 16) : '72 horas';

            if (bloquearCapturaPendiente(d)) return;
            if (d.pagado) {
                mostrarMensaje('Este comprobante ya se encuentra PAGADO.', 'ok');
                return;
            }
            if (d.expirado) {
                mostrarMensaje('El enlace de pago ha expirado (vigencia máxima de 72 horas). Solicita su renovación al área contable.', 'error');
                return;
            }
            if (d.bloqueado) {
                const hora = d.bloqueadoHasta ? d.bloqueadoHasta.replace('T', ' ').slice(11, 16) : '';
                mostrarMensaje(`Superaste el límite de 5 intentos de pago. Por seguridad el enlace está bloqueado${hora ? ' hasta las ' + hora : ''}. Vuelve a intentar más tarde o comunícate con la empresa.`, 'error');
                return;
            }
            if (d.intentosRestantes < 5) {
                mostrarMensaje(`Hubo pagos rechazados en este enlace. Te quedan ${d.intentosRestantes} intento(s).`, 'warning');
            }

            pubMetodosCard.classList.remove('hidden');
            if (!d.paypalHabilitado) {
                document.getElementById('paypalInfo').textContent =
                    'PayPal Sandbox requiere credenciales PAYPAL_CLIENT_ID / PAYPAL_CLIENT_SECRET en el servidor. Puedes usar Tarjeta Simulada para pruebas inmediatas.';
                document.getElementById('btnPagarPaypal').disabled = true;
            }

            // Captura automática al volver de PayPal Sandbox (?paypalResultado=ok&token=ORDER_ID)
            const params = new URLSearchParams(window.location.search);
            const paypalToken = params.get('token');
            const paypalResultado = params.get('paypalResultado');
            if (paypalResultado === 'cancelado') {
                mostrarMensaje('El pago en PayPal Sandbox fue cancelado por el usuario.', 'warning');
            } else if (paypalToken) {
                mostrarMensaje('Confirmando captura en PayPal Sandbox...', 'warning');
                let pago;
                try {
                    pago = await fetchJson(`/api/public/pagos/${encodeURIComponent(codigoPago)}/paypal/capturar`, {
                        method: 'POST', body: { idOrdenExterna: paypalToken }
                    });
                } catch (error) {
                    // Ante una respuesta incierta, consultar estado antes de volver a ofrecer cobro.
                    pubMetodosCard.classList.add('hidden');
                    await cargarDetalleSinLoops();
                    throw error;
                }
                mostrarMensaje(`Pago en PayPal aprobado (${pago.codigoOperacion}).`, 'ok');
                mostrarRecibo(pago);
                await cargarDetalleSinLoops();
            }
        } catch (err) {
            pubCargando.classList.add('hidden');
            mostrarMensaje(err.message, 'error');
        }
    }

    async function cargarDetalleSinLoops() {
        try {
            const d = await fetchJson(`/api/public/pagos/${encodeURIComponent(codigoPago)}`);
            document.getElementById('pubEstado').textContent = d.estado;
            if (bloquearCapturaPendiente(d)) return;
            if (!d.pagado && !d.expirado && !d.bloqueado) pubMetodosCard.classList.remove('hidden');
        } catch { /* ignore */ }
    }

    document.getElementById('tabTarjeta').onclick = () => {
        document.getElementById('tabTarjeta').classList.add('active');
        document.getElementById('tabPaypal').classList.remove('active');
        document.getElementById('panelTarjeta').classList.remove('hidden');
        document.getElementById('panelPaypal').classList.add('hidden');
    };

    document.getElementById('tabPaypal').onclick = () => {
        document.getElementById('tabPaypal').classList.add('active');
        document.getElementById('tabTarjeta').classList.remove('active');
        document.getElementById('panelPaypal').classList.remove('hidden');
        document.getElementById('panelTarjeta').classList.add('hidden');
    };

    document.getElementById('formTarjetaPublica').onsubmit = async (e) => {
        e.preventDefault();
        const btn = document.getElementById('btnPagarTarjeta');
        btn.disabled = true;
        try {
            const pago = await fetchJson(`/api/public/pagos/${encodeURIComponent(codigoPago)}/simulada`, {
                method: 'POST',
                body: {
                    numeroTarjeta: document.getElementById('cardNum').value.trim(),
                    titular: document.getElementById('cardHolder').value.trim(),
                    vencimiento: document.getElementById('cardExp').value.trim(),
                    cvv: document.getElementById('cardCvv').value.trim()
                }
            });
            mostrarMensaje(`Pago aprobado (${pago.codigoOperacion}).`, 'ok');
            mostrarRecibo(pago);
            await cargarDetalleSinLoops();
        } catch (err) {
            mostrarMensaje(err.message, 'error');
            if (/bloquead/i.test(err.message)) {
                pubMetodosCard.classList.add('hidden');
            }
        } finally {
            btn.disabled = false;
        }
    };

    document.getElementById('btnPagarPaypal').onclick = async () => {
        const btn = document.getElementById('btnPagarPaypal');
        btn.disabled = true;
        try {
            const orden = await fetchJson(`/api/public/pagos/${encodeURIComponent(codigoPago)}/paypal/orden`, {
                method: 'POST'
            });
            if (orden.approvalUrl) {
                window.location.href = orden.approvalUrl;
            } else {
                throw new Error('PayPal Sandbox no devolvió la URL de aprobación.');
            }
        } catch (err) {
            mostrarMensaje(err.message, 'error');
            btn.disabled = false;
        }
    };

    cargarDetalle().catch(console.error);
})();
