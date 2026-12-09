(function () {
    const codigoPago = window.__CODIGO_PAGO__ || window.location.pathname.split('/').pop();
    const pubAlerta = document.getElementById('pubAlerta');
    const pubCargando = document.getElementById('pubCargando');
    const pubDetalle = document.getElementById('pubDetalle');
    const pubMetodosCard = document.getElementById('pubMetodosCard');
    const pubReciboCard = document.getElementById('pubReciboCard');
    const btnPdfPublico = document.getElementById('btnPdfPublico');
    const CLAVE_RECIBO = `sigoc-recibo-${codigoPago}`;
    const METODOS = { TARJETA_SIMULADA: 'Tarjeta (simulada)', PAYPAL_SANDBOX: 'PayPal Sandbox' };

    const formatoImporte = new Intl.NumberFormat('es-PE', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
    const soles = valor => `S/ ${formatoImporte.format(Number(valor || 0))}`;
    const dolares = valor => `$ ${formatoImporte.format(Number(valor || 0))} USD`;

    // venceEl llega en ISO (AAAA-MM-DDTHH:mm); se muestra sin convertir zona horaria.
    const fechaHora = iso => iso.replace('T', ' ').slice(0, 16);

    function pintarEstado(estado) {
        const clases = { PAGADO: 'badge-ok', EMITIDO: 'badge-info', PENDIENTE_CAPTURA: 'badge-warn' };
        const badge = document.getElementById('pubEstado');
        badge.className = `badge ${clases[String(estado || '').trim().toUpperCase()] || 'badge-info'}`;
        badge.textContent = estado;
    }

    function pintarVigencia(detalle) {
        document.getElementById('pubVigenciaTexto').textContent = detalle.expirado ? 'Enlace vencido el' : 'Enlace vigente hasta';
        document.getElementById('pubVence').textContent = detalle.venceEl ? fechaHora(detalle.venceEl) : '-';
        if (detalle.venceEl) document.getElementById('pubVigencia').classList.remove('hidden');
    }

    function marcarProcesando(btn, etiqueta = btn) {
        const texto = etiqueta.textContent;
        btn.disabled = true;
        btn.classList.add('is-loading');
        etiqueta.textContent = 'Procesando…';
        return () => {
            btn.disabled = false;
            btn.classList.remove('is-loading');
            etiqueta.textContent = texto;
        };
    }

    // Mismo criterio de prefijos que la pasarela del servidor.
    function marcaTarjeta(digitos) {
        if (!digitos || digitos.startsWith('4')) return 'VISA';
        if (/^3[47]/.test(digitos)) return 'AMEX';
        if (/^(5[1-5]|222[1-9]|22[3-9]|2[3-6]|27[01]|2720)/.test(digitos)) return 'MASTERCARD';
        return 'TARJETA';
    }

    // Vista previa de la tarjeta: solo los 4 primeros y 4 últimos dígitos; el CVV nunca se muestra.
    function enmascararTarjeta(valor) {
        const digitos = valor.replaceAll(/\D/g, '');
        document.getElementById('pubTarjetaMarca').textContent = marcaTarjeta(digitos);
        if (!digitos) return '4111 •••• •••• 1111';
        const finales = digitos.length >= 13 ? digitos.slice(-4) : '••••';
        return `${digitos.slice(0, 4).padEnd(4, '•')} •••• •••• ${finales}`;
    }

    // Normaliza lo que se escribe sin borrar lo válido: solo dígitos en número, vencimiento y CVV.
    const NORMALIZAR = {
        cardNum: v => v.replaceAll(/\D/g, '').slice(0, 19).replaceAll(/(\d{4})(?=\d)/g, '$1 '),
        cardExp: v => {
            const d = v.replaceAll(/\D/g, '').slice(0, 4);
            return d.length > 2 ? `${d.slice(0, 2)}/${d.slice(2)}` : d;
        },
        cardCvv: v => v.replaceAll(/\D/g, '').slice(0, 4),
        cardHolder: v => v.replaceAll(/[^\p{L} .'-]/gu, '').slice(0, 120)
    };

    function enlazarVistaTarjeta(idCampo, idVista, formatear) {
        const campo = document.getElementById(idCampo);
        campo.addEventListener?.('input', () => {
            const normalizar = NORMALIZAR[idCampo];
            if (normalizar && normalizar(campo.value) !== campo.value) campo.value = normalizar(campo.value);
            if (idVista) document.getElementById(idVista).textContent = formatear(campo.value);
        });
    }

    /** Validación previa al envío; el servidor vuelve a validar (Luhn, vigencia, intentos). */
    function errorTarjeta() {
        const numero = document.getElementById('cardNum').value.replaceAll(/\D/g, '');
        const titular = document.getElementById('cardHolder').value.trim();
        const vence = document.getElementById('cardExp').value.trim();
        const cvv = document.getElementById('cardCvv').value.trim();
        if (numero.length < 13 || numero.length > 19) return 'El número de tarjeta debe tener entre 13 y 19 dígitos.';
        if (titular.length < 3) return 'Escribe el nombre del titular como aparece en la tarjeta.';
        const m = /^(\d{2})\/(\d{2})$/.exec(vence);
        if (!m || Number(m[1]) < 1 || Number(m[1]) > 12) return 'El vencimiento debe tener el formato MM/AA (ej. 12/28).';
        if (!/^\d{3,4}$/.test(cvv)) return 'El CVV debe tener 3 o 4 dígitos.';
        return null;
    }

    function mostrarMensaje(texto, tipo = 'ok') {
        pubAlerta.textContent = texto;
        pubAlerta.className = 'alert ' + (tipo === 'error' ? 'alert-error' : tipo === 'warning' ? 'alert-warning' : 'alert-ok');
        pubAlerta.classList.remove('hidden');
        // En celular el aviso queda fuera de pantalla si no se lleva a la vista.
        pubAlerta.scrollIntoView?.({ block: 'center', behavior: 'smooth' });
    }

    /** opts.cobra marca las solicitudes cuyo resultado puede quedar incierto si no hay respuesta. */
    async function fetchJson(url, opts = {}) {
        const metodo = opts.method || 'GET';
        const control = typeof AbortController === 'function' ? new AbortController() : null;
        const plazo = control ? setTimeout(() => control.abort(), metodo === 'GET' ? 15000 : 45000) : null;
        let res;
        let data;
        try {
            res = await fetch(url, {
                method: metodo,
                headers: opts.body ? { 'Content-Type': 'application/json' } : {},
                body: opts.body ? JSON.stringify(opts.body) : undefined,
                signal: control?.signal
            });
            data = await res.json().catch(() => ({}));
            if (control?.signal.aborted) throw new Error('Plazo agotado');
        } catch {
            const error = new Error(opts.cobra
                ? 'No recibimos respuesta y no sabemos si el pago se procesó. No pagues de nuevo: recarga la página en un minuto para ver el estado.'
                : 'No se pudo conectar con el servidor. Revisa tu conexión y vuelve a intentarlo.');
            error.incierto = Boolean(opts.cobra);
            throw error;
        } finally {
            if (plazo) clearTimeout(plazo);
        }
        if (!res.ok) {
            const respaldo = res.status >= 500
                ? 'El servicio de pagos no está disponible en este momento. Inténtalo de nuevo en unos minutos.'
                : 'No se pudo procesar la solicitud.';
            throw new Error(data.mensaje || data.error || respaldo);
        }
        return data;
    }

    // La constancia se recuerda en este navegador para que sobreviva a una recarga.
    function guardarRecibo(pago) {
        const { codigoOperacion, pasarela, metodoPago, monto, fechaPago, marcaTarjeta: marca, ultimos4 } = pago;
        try {
            localStorage.setItem(CLAVE_RECIBO,
                JSON.stringify({ codigoOperacion, pasarela, metodoPago, monto, fechaPago, marcaTarjeta: marca, ultimos4 }));
        } catch { /* almacenamiento no disponible: la constancia solo se ve ahora */ }
    }

    function leerRecibo() {
        try {
            return JSON.parse(localStorage.getItem(CLAVE_RECIBO));
        } catch {
            return null;
        }
    }

    function marcarPagado() {
        document.getElementById('pubTotalEtiqueta').textContent = 'Total Pagado (PEN)';
        document.getElementById('pubVigencia').classList.add('hidden');
    }

    function mostrarRecibo(pago) {
        marcarPagado();
        pubMetodosCard.classList.add('hidden');
        pubReciboCard.classList.remove('hidden');
        const cont = document.getElementById('pubReciboContenido');
        cont.replaceChildren();

        const grid = document.createElement('div');
        grid.className = 'kv-grid';

        const metodo = METODOS[pago.pasarela] || METODOS[pago.metodoPago];
        const items = [
            ['Código de Operación', pago.codigoOperacion],
            ['Método de Pago', metodo],
            ['Tarjeta', pago.ultimos4 ? `${pago.marcaTarjeta || ''} •••• ${pago.ultimos4}`.trim() : null],
            ['Importe Pagado', soles(pago.monto)],
            ['Fecha de Pago', pago.fechaPago ? fechaHora(pago.fechaPago) : null]
        ].filter(([, valor]) => valor);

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
        p.textContent = pago.codigoOperacion
            ? 'Tu pago quedó registrado. Guarda el código de operación como constancia.'
            : 'Este comprobante ya está pagado. Puedes descargarlo en PDF desde la parte superior.';
        cont.appendChild(grid);
        cont.appendChild(p);
        pubReciboCard.scrollIntoView?.({ block: 'nearest', behavior: 'smooth' });
    }

    function confirmarPago(pago, mensaje) {
        guardarRecibo(pago);
        mostrarMensaje(mensaje, 'ok');
        mostrarRecibo(pago);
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
            pintarEstado(d.estado);
            document.getElementById('pubObra').textContent = d.nombreObra;
            document.getElementById('pubCliente').textContent = d.clienteNombre;
            document.getElementById('pubVal').textContent = `N° ${d.numeroValorizacion} · ${d.periodoValorizacion} (${Number(d.porcentajeAvancePeriodo).toFixed(2)}%)`;
            document.getElementById('pubSubtotal').textContent = soles(d.subtotal);
            document.getElementById('pubIgv').textContent = soles(d.igv);
            document.getElementById('pubTotalPen').textContent = soles(d.totalPen);
            document.getElementById('pubPagarTexto').textContent = `Pagar ${soles(d.totalPen)}`;
            document.getElementById('pubTotalUsd').textContent = `${dolares(d.montoUsdEstimado)} (T.C. ${Number(d.tipoCambioUsdPen).toFixed(4)})`;
            pintarVigencia(d);

            if (bloquearCapturaPendiente(d)) return;
            if (d.pagado) {
                mostrarMensaje('Este comprobante ya se encuentra PAGADO.', 'ok');
                mostrarRecibo(leerRecibo() || { monto: d.totalPen });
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
                    'PayPal no está disponible en este momento. Puedes completar el pago con tarjeta.';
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
                        method: 'POST', body: { idOrdenExterna: paypalToken }, cobra: true
                    });
                } catch (error) {
                    // Ante una respuesta incierta, consultar estado antes de volver a ofrecer cobro.
                    pubMetodosCard.classList.add('hidden');
                    const actual = await cargarDetalleSinLoops();
                    if (!actual?.pagado) throw error;
                    confirmarPago({ monto: actual.totalPen }, 'El pago sí se registró correctamente.');
                    return;
                }
                confirmarPago(pago, `Pago en PayPal aprobado (${pago.codigoOperacion}).`);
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
            pintarEstado(d.estado);
            if (bloquearCapturaPendiente(d)) return d;
            if (d.pagado) marcarPagado();
            else if (!d.expirado && !d.bloqueado) pubMetodosCard.classList.remove('hidden');
            return d;
        } catch {
            return null;
        }
    }

    document.getElementById('tabTarjeta').onclick = () => {
        document.getElementById('tabTarjeta').classList.add('active');
        document.getElementById('tabPaypal').classList.remove('active');
        document.getElementById('panelTarjeta').classList.remove('hidden');
        document.getElementById('panelPaypal').classList.add('hidden');
        document.getElementById('tabTarjeta').setAttribute('aria-pressed', 'true');
        document.getElementById('tabPaypal').setAttribute('aria-pressed', 'false');
    };

    document.getElementById('tabPaypal').onclick = () => {
        document.getElementById('tabPaypal').classList.add('active');
        document.getElementById('tabTarjeta').classList.remove('active');
        document.getElementById('panelPaypal').classList.remove('hidden');
        document.getElementById('panelTarjeta').classList.add('hidden');
        document.getElementById('tabPaypal').setAttribute('aria-pressed', 'true');
        document.getElementById('tabTarjeta').setAttribute('aria-pressed', 'false');
    };

    document.getElementById('formTarjetaPublica').onsubmit = async (e) => {
        e.preventDefault();
        const btnPagar = document.getElementById('btnPagarTarjeta');
        if (btnPagar.disabled) return;
        const invalido = errorTarjeta();
        if (invalido) {
            mostrarMensaje(invalido, 'error');
            return;
        }
        const restaurar = marcarProcesando(btnPagar, document.getElementById('pubPagarTexto'));
        try {
            const pago = await fetchJson(`/api/public/pagos/${encodeURIComponent(codigoPago)}/simulada`, {
                method: 'POST',
                body: {
                    numeroTarjeta: document.getElementById('cardNum').value.trim(),
                    titular: document.getElementById('cardHolder').value.trim(),
                    vencimiento: document.getElementById('cardExp').value.trim(),
                    cvv: document.getElementById('cardCvv').value.trim()
                },
                cobra: true
            });
            confirmarPago(pago, `Pago aprobado (${pago.codigoOperacion}).`);
            await cargarDetalleSinLoops();
        } catch (err) {
            if (err.incierto) {
                pubMetodosCard.classList.add('hidden');
                const actual = await cargarDetalleSinLoops();
                if (actual?.pagado) {
                    confirmarPago({ monto: actual.totalPen }, 'El pago sí se registró correctamente.');
                    return;
                }
            }
            mostrarMensaje(err.message, 'error');
            if (/bloquead/i.test(err.message)) {
                pubMetodosCard.classList.add('hidden');
            }
        } finally {
            restaurar();
        }
    };

    document.getElementById('btnPagarPaypal').onclick = async () => {
        const restaurar = marcarProcesando(document.getElementById('btnPagarPaypal'));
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
            restaurar();
        }
    };

    document.getElementById('btnImprimirRecibo').onclick = () => window.print();

    enlazarVistaTarjeta('cardNum', 'pubTarjetaNumero', enmascararTarjeta);
    enlazarVistaTarjeta('cardHolder', 'pubTarjetaTitular', valor => valor.trim().toUpperCase() || 'JUAN PEREZ');
    enlazarVistaTarjeta('cardExp', 'pubTarjetaVence', valor => valor.trim() || '12/28');
    enlazarVistaTarjeta('cardCvv', null, valor => valor);

    cargarDetalle().catch(console.error);
})();
