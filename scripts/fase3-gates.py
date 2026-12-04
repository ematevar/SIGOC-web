"""G0–G7 de FASE-3: verify real, arquitectura, JS y navegador sin omisiones."""
import argparse
import json
import re
import subprocess
import sys
from pathlib import Path

root = Path(__file__).resolve().parents[1]
p = argparse.ArgumentParser();
p.add_argument('--verify-log', type=Path, required=True);
p.add_argument('--output', type=Path);
args = p.parse_args()
base = subprocess.run(
    [sys.executable, str(root / 'scripts/fase2-gates.py'), '--verify-log', str(args.verify_log.resolve())], cwd=root,
    capture_output=True, text=True, encoding='utf8', errors='replace')
if base.returncode: print(base.stdout);print(base.stderr, file=sys.stderr);sys.exit(base.returncode)
r = json.loads(base.stdout)
r['frontend_linea_base'] = r['frontend']
pruebas = sorted((root / 'scripts').glob('fase*-*.test.cjs'))
js = subprocess.run(['node', '--experimental-vm-modules', '--test', '--test-reporter=tap',
                     *[str(f.relative_to(root)) for f in pruebas]], cwd=root, capture_output=True, text=True,
                    encoding='utf8', errors='replace')
r['frontend'] = {'exit_code': js.returncode, 'output': js.stdout + js.stderr}
for field in ['tests', 'pass', 'fail', 'skipped', 'cancelled', 'todo']:
    m = re.search(r'# ' + field + r' (\d+)', js.stdout);
    r['frontend'][field] = int(m[1]) if m else -1
browser = json.loads((root / 'target/fase3-browser.json').read_text(encoding='utf8'))
esperados = {*['navegacion_' + rol + '_cache_fria_y_caliente' for rol in
               ['ADMIN', 'GERENTE', 'RESIDENTE', 'ALMACENERO', 'CONTADOR']],
             'navegacion_con_respuestas_fuera_de_orden', 'obras_alta_edicion_cierre_y_baja',
             'partidas_y_material_presupuestado', 'avance_fisico_y_porcentaje_ponderado',
             'clientes_DNI_RUC_normalizacion_edicion_y_baja', 'proveedor_material_y_alerta_de_stock',
             'compra_multiitem_egreso_y_rechazo_de_duplicados',
             'consumo_presupuestado_y_stock_insuficiente_sin_efectos',
             'personal_asistencia_individual_lote_FALTA_y_produccion',
             'finanzas_movimientos_manuales_y_jornal_historico',
             'planilla_preview_cierre_egresos_solape_y_congelacion',
             'cinco_reportes_graficos_filtros_y_15_exportaciones',
             'valorizacion_preview_emision_PDF_renovacion_y_copia', 'tipo_cambio_y_pago_interno_unico_por_comprobante',
             'pago_publico_tarjeta_y_pasarela_durable', 'reserva_incierta_no_ofrece_ni_repite_captura',
             'incertidumbre_durante_callback_oculta_cobro_y_no_reintenta',
             'usuarios_ADMIN_alta_y_estado_sin_doble_manejador',
             'clave_inicial_obligatoria_y_logout_204', 'sesion_expirada_redirige_desde_el_transporte_401'}
fase4={'fase4_'+n for n in ['enrolamiento_facial_con_consentimiento','marcacion_facial_entrada','marcacion_facial_salida','coincidencia_dudosa_confirmacion_1a1','rostro_desconocido_y_respaldo_manual','responsive_movil_360x800','responsive_laptop_1366x768','responsive_monitor_2560x1440']}
esperados |= fase4
esperados.add('fase4_terminal_autorizado_obra_aislada_y_cierre')
actual = [x['name'] for x in browser['scenarios']]
r['browser'] = {'version': browser.get('browser_version'), 'scenarios': browser['scenarios'], 'tests': len(actual),
                'browser_closed': browser.get('browser_closed'), 'page_errors': browser.get('page_errors'),
                'api_errors': browser.get('api_errors')}
selectores = json.loads((root / 'target/fase3-selectores.json').read_text(encoding='utf8'))
propietarios = {}
for line in (root / 'target/fase3-propietarios.txt').read_text(encoding='utf8').splitlines():
    owner, counts = line.split('=', 1);
    classes, api = counts.split(',api=');
    propietarios[owner] = {'classes': int(classes), 'api': int(api)}
arquitectura = [s for s in r['surefire']['suites'] if
                '.architecture.' in s['name'] or s['name'].endswith('.ArquitecturaHexagonalFitnessTest')]
r['architecture'] = {'tests': sum(s['tests'] for s in arquitectura), 'selectors': selectores, 'owners': propietarios,
                     'sql_inventory': json.loads((root / 'docs/fase3/sql-inventory.json').read_text(encoding='utf8'))}
config = (root / 'src/main/java/com/sigoc/sigoc_web/bootstrap/CasosUsoConfig.java').read_text(encoding='utf8')
checks = {'frontend_all_passed': js.returncode == 0 and r['frontend']['tests'] >= 29 and all(
    r['frontend'][k] == 0 for k in ['fail', 'skipped', 'cancelled', 'todo']),
          'admin_concurrency_mysql_executed': any(
              s['name'].endswith('.AdministracionUsuariosMySqlIT') and s['tests'] >= 2 and all(
                  s[k] == 0 for k in ['failures', 'errors', 'skipped']) for s in r['failsafe']['suites']),
          'browser_scenarios_complete': len(actual) == len(esperados) and set(actual) == esperados and all(
              x.get('passed') is True for x in browser['scenarios']),
          'browser_closed_without_runtime_or_api_errors': browser.get('passed') is True and browser.get(
              'browser_closed') is True and browser.get('page_errors') == [] and browser.get('api_errors') == [],
          'browser_mysql_it_executed': any(
              s['name'].endswith('.NavegadorFase3MySqlIT') and s['tests'] == 1 for s in r['failsafe']['suites']),
          'architecture_nonempty': r['architecture']['tests'] >= 23 and all(n > 0 for n in selectores.values()) and len(
              propietarios) == 10 and all(v['classes'] > 0 and v['api'] > 0 for v in propietarios.values()),
           'single_capture_pipeline': 'new ProcesarPagoExterno(' in config and
              '${sigoc.pago.capturas-habilitadas:true}' in config and
              not (root / 'src/main/java/com/sigoc/sigoc_web/modules/cobranza/application/usecases/CapturaExternaConmutada.java').exists() and
              not (root / 'src/main/java/com/sigoc/sigoc_web/modules/cobranza/application/usecases/CapturaExternaDurable.java').exists(),
          'capture_startup_guards_executed': any(
              s['name'].endswith('.FlujoUnicoCapturaTest') and s['tests'] >= 3 and all(
                  s[k] == 0 for k in ['failures', 'errors', 'skipped']) for s in r['surefire']['suites']),
          'durable_capture_mysql_executed': any(
              s['name'].endswith('.CapturaDurableMySqlIT') and s['tests'] >= 29 and all(
                  s[k] == 0 for k in ['failures', 'errors', 'skipped']) for s in r['failsafe']['suites'])}
checks['biometria_migration_mysql_executed'] = any(s['name'].endswith('.MigracionBiometriaMySqlIT') and s['tests'] >= 1 and all(s[k] == 0 for k in ['failures','errors','skipped']) for s in r['failsafe']['suites'])
checks['biometria_opencv_models_exercised'] = any(s['name'].endswith('.MotorFacialOpenCvAdapterTest') and s['tests'] >= 1 and all(s[k] == 0 for k in ['failures','errors','skipped']) for s in r['surefire']['suites'])
checks['terminal_security_exercised'] = any(s['name'].endswith('.TerminalAsistenciaSeguridadTest') and s['tests'] >= 7 and all(s[k] == 0 for k in ['failures','errors','skipped']) for s in r['surefire']['suites'])
r['fase3_checks'] = checks;
r['passed'] = r['passed'] and all(checks.values());
r['scope'] = 'FASE-3 G0–G7 + integracion facial y terminal /marcar-asistencia; navegador real y MySQL aislado; validacion biometrica con personas pendiente; flujo externo unico.'
r['head'] = subprocess.check_output(['git', 'rev-parse', 'HEAD'], cwd=root, text=True).strip()
text = json.dumps(r, ensure_ascii=False, indent=2) + '\n'
if args.output: args.output.parent.mkdir(parents=True, exist_ok=True);args.output.write_text(text, encoding='utf8')
print(text);
sys.exit(0 if r['passed'] else 1)
