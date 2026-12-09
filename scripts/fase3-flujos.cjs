const assert = require('node:assert/strict');
module.exports = async ({browser, base, escenario, nuevaPagina, login, navegar, listo}) => {
    const paginas = new Map();
    const estado = {};
    const fecha = (dias = 0) => {
        const hoy = new Intl.DateTimeFormat('en-CA', {
            timeZone: 'America/Lima', year: 'numeric', month: '2-digit', day: '2-digit'
        }).format(new Date());
        const d = new Date(hoy + 'T12:00:00Z');
        d.setUTCDate(d.getUTCDate() + dias);
        return d.toISOString().slice(0, 10);
    };

    async function pagina(rol) {
        if (!paginas.has(rol)) {
            const context = await browser.newContext({acceptDownloads: true});
            const page = await nuevaPagina(context);
            await login(page, rol.toLowerCase());
            paginas.set(rol, {page, context});
        }
        return paginas.get(rol).page;
    }

    async function api(page, url, method = 'GET', body) {
        return page.evaluate(async ({url, method, body}) => {
            const r = await fetch(url, {
                method, credentials: 'same-origin', headers: {
                    'Content-Type': 'application/json', 'X-CSRF-TOKEN': document.body.dataset.csrf
                }, ...(body ? {body: JSON.stringify(body)} : {})
            });
            const text = await r.text();
            return {status: r.status, body: text ? JSON.parse(text) : null};
        }, {url, method, body});
    }

    async function accion(page, selector, url, method, status = 201) {
        console.log('ACTION ' + method + ' ' + url + ' ' + selector);
        let cantidad = 0;
        const contar = r => {
            if (new URL(r.url()).pathname === url && r.method() === method) cantidad++;
        };
        page.on('request', contar);
        try {
            const desde = await page.evaluate(() => window.__f3Respuestas.length);
            await page.locator(selector).click();
            const handle = await page.waitForFunction(({
                                                           desde, url, method
                                                       }) => window.__f3Respuestas.slice(desde).find(r => r.url === url && r.method === method), {
                desde, url, method
            });
            const response = await handle.jsonValue();
            await handle.dispose();
            await listo(page);
            assert.equal(response.status, status, response.texto);
            assert.equal(cantidad, 1, 'Un solo comando por accion, incluso tras volver a la pantalla');
            console.log('DONE ' + method + ' ' + url + ' ' + response.status);
            return status === 204 ? null : JSON.parse(response.texto);
        } finally {
            page.off('request', contar);
        }
    }

    async function llenar(page, datos) {
        for (const [id, value] of Object.entries(datos)) await page.locator('#' + id).fill(String(value));
    }

    try {
        await escenario('obras_alta_edicion_cierre_y_baja', async () => {
            const p = await pagina('GERENTE');
            await navegar(p, 'Obras');
            await llenar(p, {
                obNombre: 'Obra modular F3',
                obCliente: 'Cliente registrado F3',
                obUbicacion: 'Lima',
                obPresup: 1000,
                obIni: fecha(-7),
                obFin: fecha(30)
            });
            const obra = await accion(p, '#formObra button[type=submit]', '/api/obras', 'POST');
            estado.obra = obra.idObra;
            await p.locator(`[data-edit="${estado.obra}"]`).click();
            await p.locator('#obNombre').fill('Obra modular F3 editada');
            await accion(p, '#formObra button[type=submit]', `/api/obras/${estado.obra}`, 'PUT', 200);
            assert.equal((await api(p, '/api/obras')).body.find(o => o.idObra === estado.obra).nombre, 'Obra modular F3 editada');
            const auxiliar = await api(p, '/api/obras', 'POST', {
                nombre: 'Obra cierre F3',
                cliente: 'Cliente F3',
                ubicacion: 'Lima',
                presupuestoTotal: 100,
                fechaInicioPlan: fecha(-7),
                fechaFinPlan: fecha(30),
                estado: 'En Ejecución'
            });
            assert.equal(auxiliar.status, 201);
            await navegar(p, 'Obras');
            await accion(p, `[data-close="${auxiliar.body.idObra}"]`, `/api/obras/${auxiliar.body.idObra}/cerrar`, 'POST', 204);
            assert.equal((await api(p, '/api/obras')).body.find(o => o.idObra === auxiliar.body.idObra).operable, false);
            await accion(p, `[data-del="${auxiliar.body.idObra}"]`, `/api/obras/${auxiliar.body.idObra}`, 'DELETE', 204);
        });
        await escenario('partidas_y_material_presupuestado', async () => {
            const p = await pagina('RESIDENTE');
            await navegar(p, 'Partidas y Presupuesto');
            await p.locator('#parObraSel').selectOption(String(estado.obra));
            await listo(p);
            await llenar(p, {parNombre: 'Partida modular F3', parUnidad: 'm2', parMetrado: 100, parPeso: 100});
            const partida = await accion(p, '#formPartida button[type=submit]', '/api/partidas', 'POST');
            estado.partida = partida.idPartida;
            await p.locator(`[data-mats="${estado.partida}"]`).click();
            await listo(p);
            await p.locator('#pmMaterial').selectOption('300');
            await p.locator('#pmCant').fill('10');
            await accion(p, '#formMatPartida button[type=submit]', `/api/partidas/${estado.partida}/materiales`, 'POST', 200);
            const mats = await api(p, `/api/partidas/${estado.partida}/materiales`);
            assert.equal(mats.body.length, 1);
            assert.equal(mats.body[0].idMaterial, 300);
        });
        await escenario('avance_fisico_y_porcentaje_ponderado', async () => {
            const p = await pagina('RESIDENTE');
            await navegar(p, 'Avances Físicos');
            await p.locator('#avObra').selectOption(String(estado.obra));
            await listo(p);
            await p.locator('#avPartida').selectOption(String(estado.partida));
            await llenar(p, {avFecha: fecha(-1), avPct: 50, avObs: 'Evidencia sintetica F3'});
            await accion(p, '#formAvance button[type=submit]', '/api/avances', 'POST');
            assert.match(await p.locator('#avPctTxt').innerText(), /50\.00%/);
        });
        await escenario('clientes_DNI_RUC_normalizacion_edicion_y_baja', async () => {
            const p = await pagina('GERENTE');
            await navegar(p, 'Clientes');
            await p.locator('#clTipo').selectOption('DNI');
            await listo(p);
            assert.equal(await p.locator('#clDoc').getAttribute('maxlength'), '8');
            await p.locator('#clDoc').fill('12ab3456');
            assert.match(await p.locator('#clDoc').inputValue(), /^\d+$/);
            await llenar(p, {clDoc: '123', clNombre: 'Cliente Modular', clTel: '952123456'});
            // El DNI incompleto se detiene en el navegador: mensaje junto al campo, sin solicitud ni datos borrados.
            let enviadosInvalidos = 0;
            const contarInvalido = r => { if (new URL(r.url()).pathname === '/api/clientes' && r.method() === 'POST') enviadosInvalidos++; };
            p.on('request', contarInvalido);
            await p.locator('#formCliente button[type=submit]').click();
            await p.waitForSelector('#clDoc[aria-invalid="true"]');
            p.off('request', contarInvalido);
            assert.equal(enviadosInvalidos, 0);
            assert.match(await p.locator('#clDoc').locator('xpath=..').locator('.field-error').innerText(), /DNI/);
            assert.equal(await p.locator('#clNombre').inputValue(), 'Cliente Modular');
            await p.locator('#clDoc').fill('87654321');
            const cliente = await accion(p, '#formCliente button[type=submit]', '/api/clientes', 'POST');
            await p.locator(`[data-editc="${cliente.idCliente}"]`).click();
            await p.locator('#clNombre').fill('Cliente Actualizado');
            await accion(p, '#formCliente button[type=submit]', `/api/clientes/${cliente.idCliente}`, 'PUT', 200);
            assert.equal((await api(p, '/api/clientes')).body.find(c => c.idCliente === cliente.idCliente).nombreRazonSocial, 'Cliente Actualizado');
            await accion(p, `[data-delc="${cliente.idCliente}"]`, `/api/clientes/${cliente.idCliente}`, 'DELETE', 204);
            await llenar(p, {clDoc: '20609998887', clNombre: 'Empresa modular F3', clTel: '952123456'});
            const empresa = await accion(p, '#formCliente button[type=submit]', '/api/clientes', 'POST');
            assert.equal(empresa.tipoDocumento, 'RUC');
            await accion(p, `[data-delc="${empresa.idCliente}"]`, `/api/clientes/${empresa.idCliente}`, 'DELETE', 204);
        });

        await escenario('proveedor_material_y_alerta_de_stock', async () => {
            const g = await pagina('GERENTE');
            await navegar(g, 'Proveedores');
            await llenar(g, {prRazon: 'Proveedor modular F3', prRuc: '20609998888', prTel: '952123456', prDir: 'Lima'});
            const proveedor = await accion(g, '#formProv button[type=submit]', '/api/proveedores', 'POST');
            estado.proveedor = proveedor.idProveedor;
            const p = await pagina('ALMACENERO');
            await navegar(p, 'Materiales y Stock');
            await llenar(p, {matNombre: 'Material modular F3', matUnidad: 'kg', matMin: 5, matCosto: 2});
            const material = await accion(p, '#formMat button[type=submit]', '/api/materiales', 'POST');
            estado.material = material.idMaterial;
            assert.equal(await p.locator('#stockAlertBanner').evaluate(e => e.classList.contains('hidden')), false);
            assert.match(await p.locator('#stockAlertBanner').innerText(), /Material modular F3/);
        });
        await escenario('compra_multiitem_egreso_y_rechazo_de_duplicados', async () => {
            const p = await pagina('ALMACENERO');
            await navegar(p, 'Compras de Materiales');
            await p.locator('#coProv').selectOption(String(estado.proveedor));
            await p.locator('#coObra').selectOption(String(estado.obra));
            await llenar(p, {coNum: 'F3-COMPRA-01', coFecha: fecha(-1)});
            await p.locator('#tbCompraItems .ci-mat').first().selectOption('300');
            await p.locator('#tbCompraItems .ci-cant').first().fill('2');
            await p.locator('#tbCompraItems .ci-precio').first().fill('5');
            await p.locator('#btnAddItemCompra').click();
            await p.locator('#tbCompraItems .ci-mat').nth(1).selectOption(String(estado.material));
            await p.locator('#tbCompraItems .ci-cant').nth(1).fill('3');
            await p.locator('#tbCompraItems .ci-precio').nth(1).fill('2');
            const compra = await accion(p, '#formCompra button[type=submit]', '/api/compras', 'POST');
            estado.compra = compra.idCompra;
            let mats = (await api(p, '/api/materiales')).body;
            assert.equal(Number(mats.find(m => m.idMaterial === 300).stockActual), 102);
            assert.equal(Number(mats.find(m => m.idMaterial === estado.material).stockActual), 3);
            const contador = await pagina('CONTADOR');
            const egresos = (await api(contador, '/api/finanzas/egresos')).body.filter(e => e.idCompra === estado.compra);
            assert.equal(egresos.length, 1);
            assert.equal(Number(egresos[0].monto), 16);
            assert.equal(egresos[0].idObra, estado.obra);
            const antes = (await api(p, '/api/compras')).body.length;
            await p.locator('#coProv').selectOption(String(estado.proveedor));
            await p.locator('#coObra').selectOption(String(estado.obra));
            await llenar(p, {coNum: 'F3-DUP-01', coFecha: fecha(-1)});
            await p.locator('#tbCompraItems .ci-mat').first().selectOption('300');
            await p.locator('#btnAddItemCompra').click();
            await p.locator('#tbCompraItems .ci-mat').nth(1).selectOption('300');
            await accion(p, '#formCompra button[type=submit]', '/api/compras', 'POST', 400);
            assert.equal((await api(p, '/api/compras')).body.length, antes);
            mats = (await api(p, '/api/materiales')).body;
            assert.equal(Number(mats.find(m => m.idMaterial === 300).stockActual), 102);
        });
        await escenario('consumo_presupuestado_y_stock_insuficiente_sin_efectos', async () => {
            const p = await pagina('RESIDENTE');
            await navegar(p, 'Consumo de Materiales');
            await p.locator('#csPartida').selectOption(String(estado.partida));
            await p.locator('#csMat').selectOption('300');
            await llenar(p, {csFecha: fecha(-1), csCant: 2});
            await accion(p, '#formConsumo button[type=submit]', '/api/consumos', 'POST');
            assert.equal(Number((await api(p, '/api/materiales')).body.find(m => m.idMaterial === 300).stockActual), 100);
            const antes = (await api(p, '/api/consumos')).body.length;
            await p.locator('#csPartida').selectOption(String(estado.partida));
            await p.locator('#csMat').selectOption('300');
            await llenar(p, {csFecha: fecha(-1), csCant: 10000});
            await accion(p, '#formConsumo button[type=submit]', '/api/consumos', 'POST', 400);
            assert.match(await p.locator('#globalAlert').innerText(), /Stock insuficiente/);
            assert.equal((await api(p, '/api/consumos')).body.length, antes);
            assert.equal(Number((await api(p, '/api/materiales')).body.find(m => m.idMaterial === 300).stockActual), 100);
        });

        await escenario('personal_asistencia_individual_lote_FALTA_y_produccion', async () => {
            const p = await pagina('RESIDENTE');
            await navegar(p, 'Personal');
            await llenar(p, {
                emNombre: 'Trabajador Modular',
                emDni: '73456789',
                emCargo: 'Operario',
                emJornal: 75,
                emFecha: fecha(-10)
            });
            const empleado = await accion(p, '#formEmp button[type=submit]', '/api/empleados', 'POST');
            estado.empleado = empleado.idEmpleado;
            await navegar(p, 'Asistencia');
            await p.locator('#asObra').selectOption(String(estado.obra));
            await p.locator('#asFecha').fill(fecha(-2));
            for (const row of await p.locator('#tbAsisMatrix tr').all()) await row.locator('.as-chk').setChecked((await row.getAttribute('data-emp')) === String(estado.empleado));
            const fila = p.locator(`[data-emp="${estado.empleado}"]`);
            await fila.locator('.as-est').selectOption('FALTA');
            assert.equal(await fila.locator('.as-ent').isDisabled(), true);
            assert.equal(await fila.locator('.as-ent').inputValue(), '');
            const faltas = await accion(p, '#formAsisLote button[type=submit]', '/api/asistencias/lote', 'POST');
            assert.equal(faltas.length, 1);
            assert.equal(faltas[0].horaEntrada, null);
            assert.equal(faltas[0].horaSalida, null);
            const individual = await api(p, '/api/asistencias', 'POST', {
                idEmpleado: estado.empleado,
                idObra: estado.obra,
                fecha: fecha(-1),
                estado: 'PRESENTE',
                horaEntrada: '08:00',
                horaSalida: '17:00'
            });
            assert.equal(individual.status, 201);
            await navegar(p, 'Producción Diaria');
            await p.locator('#pdEmp').selectOption(String(estado.empleado));
            await p.locator('#pdPar').selectOption(String(estado.partida));
            await llenar(p, {pdFecha: fecha(-1), pdCant: 5});
            await accion(p, '#formProd button[type=submit]', '/api/produccion', 'POST');
            const antes = (await api(p, '/api/produccion')).body.length;
            await p.locator('#pdEmp').selectOption(String(estado.empleado));
            await p.locator('#pdPar').selectOption(String(estado.partida));
            await llenar(p, {pdFecha: fecha(), pdCant: 5});
            await accion(p, '#formProd button[type=submit]', '/api/produccion', 'POST', 400);
            assert.equal((await api(p, '/api/produccion')).body.length, antes);
            await navegar(p, 'Personal');
            await accion(p, `[data-delem="${estado.empleado}"]`, `/api/empleados/${estado.empleado}`, 'DELETE', 204);
        });

        await escenario('finanzas_movimientos_manuales_y_jornal_historico', async () => {
            const p = await pagina('CONTADOR');
            await navegar(p, 'Finanzas y Planillas');
            await p.locator('#inObra').selectOption(String(estado.obra));
            await llenar(p, {inFecha: fecha(-1), inConcepto: 'Ingreso manual F3', inMonto: '12.34'});
            const ingreso = await accion(p, '#formIngreso button[type=submit]', '/api/finanzas/ingresos', 'POST');
            assert.equal(Number(ingreso.monto), 12.34);
            await p.locator('[data-ftab=egr]').click();
            await p.locator('#egObra').selectOption(String(estado.obra));
            await llenar(p, {egFecha: fecha(-1), egConcepto: 'Egreso manual F3', egMonto: '4.56'});
            const egreso = await accion(p, '#formEgreso button[type=submit]', '/api/finanzas/egresos', 'POST');
            assert.equal(Number(egreso.monto), 4.56);
            assert.equal(egreso.idCompra, null);
            assert.equal(egreso.idCierre, null);
            await p.locator('[data-ftab=pla]').click();
            await p.locator('#clObra').selectOption(String(estado.obra));
            await llenar(p, {clDesde: fecha(-2), clHasta: fecha(-1)});
            const historico = await accion(p, '#btnPreviewPlanilla', '/api/finanzas/planillas/preview', 'GET', 200);
            assert.equal(Number(historico.totalPlanilla), 75);
            assert.equal(historico.trabajadores.length, 1);
            assert.equal(historico.trabajadores[0].idEmpleado, estado.empleado);
        });
        await escenario('planilla_preview_cierre_egresos_solape_y_congelacion', async () => {
            const p = await pagina('CONTADOR');
            await p.locator('#clObra').selectOption('100');
            await llenar(p, {clDesde: fecha(-2), clHasta: fecha(-2)});
            const preview = await accion(p, '#btnPreviewPlanilla', '/api/finanzas/planillas/preview', 'GET', 200);
            assert.equal(Number(preview.totalPlanilla), 200);
            const cierre = await accion(p, '#formCierre button[type=submit]', '/api/finanzas/planillas/cerrar', 'POST');
            estado.cierre = cierre.idCierre;
            assert.equal(Number(cierre.montoTotal), 200);
            const filas = (await api(p, '/api/finanzas/egresos')).body.filter(e => e.idCierre === estado.cierre);
            assert.equal(filas.length, 2);
            assert.equal(filas.reduce((n, e) => n + Number(e.monto), 0), 200);
            await p.locator('[data-ftab=pla]').click();
            await p.locator('#clObra').selectOption('100');
            await llenar(p, {clDesde: fecha(-2), clHasta: fecha(-2)});
            await accion(p, '#formCierre button[type=submit]', '/api/finanzas/planillas/cerrar', 'POST', 400);
            assert.equal((await api(p, '/api/finanzas/planillas')).body.filter(c => c.idCierre === estado.cierre).length, 1);
            const r = await pagina('RESIDENTE');
            const empleado = await api(r, '/api/empleados', 'POST', {
                nombresApellidos: 'Trabajador Congelacion',
                dni: '74567890',
                cargo: 'Operario',
                jornalDiario: 80,
                fechaIngreso: fecha(-10)
            });
            assert.equal(empleado.status, 201);
            const bloqueada = await api(r, '/api/asistencias', 'POST', {
                idEmpleado: empleado.body.idEmpleado,
                idObra: 100,
                fecha: fecha(-2),
                estado: 'PRESENTE',
                horaEntrada: '08:00',
                horaSalida: '17:00'
            });
            assert.equal(bloqueada.status, 400);
            const denegado = await api(r, '/api/finanzas/ingresos', 'POST', {
                idObra: 100, fecha: fecha(-1), concepto: 'No autorizado F3', monto: 1
            });
            assert.equal(denegado.status, 403);
        });

        await escenario('cinco_reportes_graficos_filtros_y_15_exportaciones', async () => {
            const p = await pagina('CONTADOR');
            await navegar(p, 'Reportes Gerenciales');
            const tipos = ['CURVA_S', 'CONSUMO_MATERIALES', 'PERSONAL_PRODUCTIVIDAD', 'FINANCIERO', 'VALORIZACIONES_COBRANZAS'];
            assert.deepEqual(await p.locator('#rpTipo option').evaluateAll(xs => xs.map(x => x.value)), tipos);
            for (const tipo of tipos) {
                await p.locator('#rpTipo').selectOption(tipo);
                await p.locator('#rpObra').selectOption('100');
                await llenar(p, {rpDesde: fecha(-7), rpHasta: fecha()});
                const reporte = await accion(p, '#formRep button[type=submit]', '/api/reportes', 'GET', 200);
                assert.equal(await p.locator('#rpTabla th').count(), reporte.columnas.length);
                assert.equal(await p.locator('#rpTabla tbody tr').count(), reporte.filas.length);
                if (reporte.filas.length) assert.equal(await p.locator('#rpChart canvas').count(), 1); else assert.match(await p.locator('#rpChart').innerText(), /Sin datos/);
                for (const formato of ['CSV', 'XLSX', 'PDF']) {
                    const respuesta = p.waitForResponse(r => new URL(r.url()).pathname === '/api/reportes/exportar');
                    const descarga = p.waitForEvent('download');
                    await p.locator(`[data-exp="${formato}"]`).click();
                    const d = await descarga;
                    const r = await respuesta;
                    assert.equal(r.status(), 200);
                    const params = new URL(d.url()).searchParams;
                    assert.equal(params.get('tipo'), tipo);
                    assert.equal(params.get('formato'), formato);
                    assert.equal(params.get('idObra'), '100');
                    assert.equal(params.get('desde'), fecha(-7));
                    assert.equal(params.get('hasta'), fecha());
                    const bytes = require('node:fs').readFileSync(await d.path());
                    assert.ok(bytes.length > 20);
                    assert.equal(bytes.subarray(0, formato === 'PDF' ? 4 : formato === 'XLSX' ? 2 : 3).toString(formato === 'CSV' ? 'hex' : 'ascii'), formato === 'PDF' ? '%PDF' : formato === 'XLSX' ? 'PK' : 'efbbbf');
                    await d.saveAs(require('node:path').resolve('target/fase3-exportaciones', tipo + '.' + formato.toLowerCase()));
                }
            }
            await llenar(p, {rpDesde: '9000-01-01', rpHasta: '9000-01-02'});
            const vacio = await accion(p, '#formRep button[type=submit]', '/api/reportes', 'GET', 200);
            assert.equal(vacio.filas.length, 0);
            assert.match(await p.locator('#rpChart').innerText(), /Sin datos para graficar/);
        });

        await escenario('valorizacion_preview_emision_PDF_renovacion_y_copia', async () => {
            const p = await pagina('CONTADOR');
            await navegar(p, 'Valorizaciones y Facturas');
            await p.locator('#valObra').selectOption(String(estado.obra));
            await llenar(p, {valIni: fecha(-2), valFin: fecha(), valFecha: fecha()});
            const preview = await accion(p, '#btnValPreview', '/api/valorizaciones/preview', 'GET', 200);
            assert.equal(Number(preview.avanceAcumulado), 50);
            assert.equal(Number(preview.total), 590);
            const val = await accion(p, '#formVal button[type=submit]', '/api/valorizaciones', 'POST');
            estado.valorizacion = val.idValorizacion;
            await p.locator('#cmpVal').selectOption(String(estado.valorizacion));
            const comp = await accion(p, '#formComp button[type=submit]', `/api/valorizaciones/${estado.valorizacion}/comprobante`, 'POST');
            estado.comprobante = comp.idComprobante;
            estado.codigoPago = comp.codigoPago;
            assert.equal(Number(comp.total), 590);
            const descarga = p.waitForEvent('download');
            await p.locator(`a[href="/api/valorizaciones/comprobantes/${estado.comprobante}/pdf"]`).click();
            const d = await descarga;
            assert.equal(require('node:fs').readFileSync(await d.path()).subarray(0, 4).toString(), '%PDF');
            const anterior = estado.codigoPago;
            const renovado = await accion(p, `[data-renlink="${estado.comprobante}"]`, `/api/valorizaciones/comprobantes/${estado.comprobante}/renovar-enlace`, 'POST', 200);
            estado.codigoPago = renovado.codigoPago;
            assert.notEqual(estado.codigoPago, anterior);
            assert.equal((await api(p, '/api/public/pagos/' + anterior)).status, 404);
            await p.context().grantPermissions(['clipboard-read', 'clipboard-write']);
            await p.locator(`[data-copylink="${estado.codigoPago}"]`).click();
            await listo(p);
            assert.equal(await p.evaluate(() => navigator.clipboard.readText()), base + '/pago/' + estado.codigoPago);
            const publico = await api(p, '/api/public/pagos/' + estado.codigoPago);
            assert.equal(publico.body.clienteNombre, 'Cliente registrado F3');
            assert.equal(Number(publico.body.totalPen), 590);
        });

        await escenario('tipo_cambio_y_pago_interno_unico_por_comprobante', async () => {
            const p = await pagina('CONTADOR');
            await navegar(p, 'Pasarela de Pagos');
            await p.locator('#tcValor').fill('3.7500');
            await accion(p, '#formTc button[type=submit]', '/api/tipo-cambio', 'PUT', 200);
            await p.locator('#pgComp').selectOption(String(estado.comprobante));
            assert.equal(Number(await p.locator('#pgMonto').inputValue()), 590);
            await p.locator('#pgCodigo').fill('F3-INTERNO-01');
            const pago = await accion(p, '#formPago button[type=submit]', '/api/pagos', 'POST');
            assert.ok(pago.idIngresoGenerado);
            estado.pago = pago.idPago;
            const ingresos = (await api(p, '/api/finanzas/ingresos')).body.filter(i => i.idIngreso === pago.idIngresoGenerado);
            assert.equal(ingresos.length, 1);
            assert.equal(Number(ingresos[0].monto), 590);
            assert.equal((await api(p, '/api/public/pagos/' + estado.codigoPago)).body.pagado, true);
            const repetido = await api(p, '/api/pagos', 'POST', {
                idObra: estado.obra,
                idValorizacion: estado.valorizacion,
                idComprobante: estado.comprobante,
                monto: 590,
                metodoPago: 'TRANSFERENCIA_SIMULADA',
                codigoOperacion: 'F3-INTERNO-02'
            });
            assert.equal(repetido.status, 400);
            assert.equal((await api(p, '/api/pagos')).body.filter(x => x.idComprobante === estado.comprobante && x.estado === 'APROBADO').length, 1);
        });
        await escenario('pago_publico_tarjeta_y_pasarela_durable', async () => {
            const context = await browser.newContext({acceptDownloads: true});
            const p = await nuevaPagina(context);
            try {
                await p.goto(base + '/pago/fase0-codigo');
                await p.locator('#pubMetodosCard:not(.hidden)').waitFor();
                await llenar(p, {
                    cardNum: '4111111111111111', cardHolder: 'PRUEBA FASE TRES', cardExp: '12/29', cardCvv: '123'
                });
                let intentos = 0;
                const contar = r => {
                    if (r.method() === 'POST' && r.url().includes('/simulada')) intentos++;
                };
                p.on('request', contar);
                const respuesta = p.waitForResponse(r => r.url().includes('/api/public/pagos/fase0-codigo/simulada'));
                await p.locator('#btnPagarTarjeta').click();
                assert.equal((await respuesta).status(), 200);
                await p.locator('#pubReciboCard:not(.hidden)').waitFor();
                assert.equal(intentos, 1);
                p.off('request', contar);
                const recibo = await p.locator('#pubReciboContenido').innerText();
                assert.match(recibo, /Código de Operación/i);
                assert.doesNotMatch(recibo, /Ingreso Contable/i);
                await p.reload();
                await p.waitForFunction(() => document.getElementById('pubEstado').textContent === 'PAGADO');
                await p.locator('#pubReciboCard:not(.hidden)').waitFor();
                assert.match(await p.locator('#pubReciboContenido').innerText(), /Código de Operación/i);
                assert.equal(await p.locator('#pubMetodosCard').evaluate(e => e.classList.contains('hidden')), true);
                await p.goto(base + '/pago/fase3-proveedor');
                await p.locator('#pubMetodosCard:not(.hidden)').waitFor();
                await p.locator('#tabPaypal').click();
                const captura = p.waitForResponse(r => r.url().includes('/api/public/pagos/fase3-proveedor/paypal/capturar'));
                await p.locator('#btnPagarPaypal').click();
                assert.equal((await captura).status(), 200);
                await p.locator('#pubReciboCard:not(.hidden)').waitFor();
                assert.match(await p.locator('#pubReciboContenido').innerText(), /Código de Operación/i);
            } finally {
                await context.close();
            }
        });
        await escenario('reserva_incierta_no_ofrece_ni_repite_captura', async () => {
            const context = await browser.newContext();
            const p = await nuevaPagina(context);
            let comandos = 0;
            p.on('request', r => {
                if (r.method() === 'POST' && r.url().includes('/api/public/pagos/')) comandos++;
            });
            try {
                await p.goto(base + '/pago/fase3-incierta?paypalResultado=ok&token=ORD-INCIERTA');
                await p.waitForFunction(() => document.getElementById('pubEstado').textContent === 'PENDIENTE_CAPTURA');
                await p.waitForLoadState('networkidle');
                assert.equal(await p.locator('#pubMetodosCard').evaluate(e => e.classList.contains('hidden')), true);
                assert.match(await p.locator('#pubAlerta').innerText(), /captura pendiente|resoluci[oó]n/i);
                assert.equal(comandos, 0);
            } finally {
                await context.close();
            }
        });

        await escenario('incertidumbre_durante_callback_oculta_cobro_y_no_reintenta', async () => {
            const context = await browser.newContext();
            const p = await nuevaPagina(context);
            let comandos = 0;
            p.on('request', r => {
                if (r.method() === 'POST' && r.url().includes('/api/public/pagos/')) comandos++;
            });
            try {
                await p.goto(base + '/pago/fase3-unknown-nueva?paypalResultado=ok&token=ORD-UNKNOWN-F3');
                await p.waitForFunction(() => document.getElementById('pubEstado').textContent === 'PENDIENTE_CAPTURA');
                await p.waitForLoadState('networkidle');
                assert.equal(await p.locator('#pubMetodosCard').evaluate(e => e.classList.contains('hidden')), true);
                assert.equal(comandos, 1);
                await p.reload();
                await p.waitForFunction(() => document.getElementById('pubEstado').textContent === 'PENDIENTE_CAPTURA');
                await p.waitForLoadState('networkidle');
                assert.equal(comandos, 1);
            } finally {
                await context.close();
            }
        });

        await escenario('usuarios_ADMIN_alta_y_estado_sin_doble_manejador', async () => {
            const p = await pagina('ADMIN');
            await navegar(p, 'Usuarios y Roles');
            await llenar(p, {usNombre: 'Usuario Modular', usLogin: 'modular', usClave: 'NuevaClaveabc9'});
            await p.locator('#usRol').selectOption('5');
            const usuario = await accion(p, '#formUser button[type=submit]', '/api/usuarios', 'POST');
            await accion(p, `[data-toggle="${usuario.idUsuario}"]`, `/api/usuarios/${usuario.idUsuario}/estado`, 'PATCH', 204);
            assert.equal((await api(p, '/api/usuarios')).body.find(u => u.idUsuario === usuario.idUsuario).activo, false);
            await accion(p, `[data-toggle="${usuario.idUsuario}"]`, `/api/usuarios/${usuario.idUsuario}/estado`, 'PATCH', 204);
            assert.equal((await api(p, '/api/usuarios')).body.find(u => u.idUsuario === usuario.idUsuario).activo, true);
        });
        await escenario('clave_inicial_obligatoria_y_logout_204', async () => {
            const context = await browser.newContext();
            const p = await nuevaPagina(context);
            let obras = 0;
            p.on('request', r => {
                if (new URL(r.url()).pathname === '/api/obras') obras++;
            });
            try {
                await login(p, 'inicial');
                await p.locator('#modalClave:not(.hidden)').waitFor();
                assert.match(await p.locator('#moduleContainer').innerText(), /Debes cambiar/);
                assert.equal(obras, 0);
                await llenar(p, {claveActual: 'PruebaFase3abc9', claveNueva: 'NuevaFase3abc9'});
                await accion(p, '#formClave button[type=submit]', '/api/auth/cambiar-clave', 'POST', 204);
                assert.equal(await p.locator('#modalClave').evaluate(e => e.classList.contains('hidden')), true);
                assert.ok(obras > 0);
                await Promise.all([p.waitForURL(base + '/login'), p.locator('#btnLogout').click()]);
                assert.equal((await api(p, '/api/obras')).status, 401);
            } finally {
                await context.close();
            }
        });
        await escenario('sesion_expirada_redirige_desde_el_transporte_401', async () => {
            const p = await pagina('CONTADOR');
            assert.equal((await api(p, '/api/auth/logout', 'POST')).status, 204);
            await Promise.all([p.waitForURL(base + '/login'), p.locator('#sidebarNav button').filter({hasText: /^Obras$/}).click()]);
            assert.equal(new URL(p.url()).pathname, '/login');
        });

        // ESCENARIOS_SIGUIENTES
    } finally {
        for (const {context} of paginas.values()) await context.close();
    }
};
