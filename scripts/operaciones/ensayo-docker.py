"""Ensayo Docker aislado: arranque, métricas privadas, respaldo y restauración sin sobrescribir."""
import argparse
import base64
import hashlib
import json
import os
from pathlib import Path
import secrets
import shutil
import ssl
import subprocess
import tempfile
import time
import urllib.request

ROOT = Path(__file__).resolve().parents[2]

def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--output', type=Path, default=ROOT / 'target/ensayo-operativo.json')
    parser.add_argument('--sin-build', action='store_true', help='Solo para repetir un ensayo con las imágenes ya construidas')
    args = parser.parse_args()
    project = 'sigoc-ensayo-' + secrets.token_hex(5)
    restored = project + '-recuperado'
    env = os.environ.copy()
    sensitive = []
    steps = []
    report = {'proyecto': project, 'pasos': steps, 'passed': False, 'limpieza': False}
    local = ROOT / '.local/operaciones'
    local.mkdir(parents=True, exist_ok=True)
    pwsh = shutil.which('pwsh')
    if not pwsh:
        raise RuntimeError('Se requiere PowerShell 7 para el respaldo AES-GCM')
    with tempfile.TemporaryDirectory(prefix='ensayo-', dir=local) as temporary:
        temporary = Path(temporary)
        empty_env = temporary / 'vacio.env'
        empty_env.write_text('', encoding='utf8')
        def redact(value):
            for secret in sensitive:
                value = value.replace(secret, '[REDACTADO]')
            return value
        def run(command, *, check=True, timeout=600, input=None):
            result = subprocess.run(command, cwd=ROOT, env=env, input=input, capture_output=True,
                                    text=True, encoding='utf8', errors='replace', timeout=timeout)
            if check and result.returncode:
                raise RuntimeError(redact((result.stdout + result.stderr)[-5000:]))
            return result
        def docker(*command, **kwargs):
            return run(['docker', *command], **kwargs).stdout.strip()
        for key in ['DB_PASSWORD', 'ROOT_PASSWORD', 'IA_KEY', 'NOTIFICACIONES_KEY', 'ANALITICA_KEY']:
            value = secrets.token_hex(24)
            env['ENSAYO_' + key] = value
            sensitive.append(value)
        env['ENSAYO_TAG'] = 'validacion'
        env['ENSAYO_BIOMETRIA_CLAVE'] = base64.b64encode(secrets.token_bytes(32)).decode()
        env['SIGOC_BACKUP_KEY'] = base64.b64encode(secrets.token_bytes(32)).decode()
        env['SIGOC_TLS_PASSWORD'] = secrets.token_hex(24)
        sensitive.extend([env['ENSAYO_BIOMETRIA_CLAVE'], env['SIGOC_BACKUP_KEY'], env['SIGOC_TLS_PASSWORD']])
        tls = temporary / 'tls'
        tls.mkdir()
        env['ENSAYO_TLS_DIR'] = str(tls)
        keytool = str(Path(env['JAVA_HOME']) / 'bin' / ('keytool.exe' if os.name == 'nt' else 'keytool')) if env.get('JAVA_HOME') else 'keytool'
        run([keytool, '-genkeypair', '-alias', 'ensayo', '-keyalg', 'RSA', '-keysize', '2048', '-validity', '2',
             '-dname', 'CN=localhost', '-ext', 'SAN=dns:localhost,ip:127.0.0.1', '-storetype', 'PKCS12',
             '-keystore', str(tls / 'server.p12'), '-storepass:env', 'SIGOC_TLS_PASSWORD', '-noprompt'])
        run([keytool, '-exportcert', '-rfc', '-alias', 'ensayo', '-keystore', str(tls / 'server.p12'),
             '-storepass:env', 'SIGOC_TLS_PASSWORD', '-file', str(tls / 'server.crt')])
        (tls / 'server.ssl.key-store-password').write_text(env['SIGOC_TLS_PASSWORD'], encoding='utf8')
        compose = ['compose', '--env-file', str(empty_env), '-f', 'compose.ensayo.yaml', '-p', project]
        restore_file = temporary / 'restauracion.yaml'
        restore_file.write_text('services:\n  ms-notificaciones:\n    volumes:\n      - recuperado:/app/data\nvolumes:\n  recuperado:\n    external: true\n    name: ' + restored + '\n', encoding='utf8')
        restore_compose = ['compose', '--env-file', str(empty_env), '-f', 'compose.ensayo.yaml', '-f', str(restore_file), '-p', project]
        def construir():
            # Cada imagen descarga dependencias desde cero; un rechazo temporal del repositorio no debe tumbar el ensayo.
            for intento in range(1, 4):
                try:
                    docker(*compose, 'build', timeout=1800)
                    return
                except RuntimeError as error:
                    if intento == 3:
                        raise
                    print(f'Intento {intento} de construcción fallido: ' + str(error)[-1500:], flush=True)
                    time.sleep(intento * 30)
        def mark(name):
            steps.append({'nombre': name, 'passed': True})
            print('OK: ' + name, flush=True)
        def ready(service):
            cid = docker(*compose, 'ps', '--all', '--quiet', service)
            deadline = time.monotonic() + 180
            while time.monotonic() < deadline:
                info = json.loads(docker('inspect', cid))[0]
                if info['State'].get('Health', {}).get('Status') == 'healthy':
                    return cid
                if not info['State']['Running']:
                    raise RuntimeError('Se detuvo ' + service)
                time.sleep(2)
            raise RuntimeError('No quedó saludable: ' + service)
        def inside(url, key=None, data=None, expect=200):
            command = ['curl', '-sS', '--max-time', '10', '-w', '\n%{http_code}', url]
            if key: command += ['-H', 'X-Api-Key: ' + key]
            if data is not None: command += ['-H', 'Content-Type: application/json', '--data-binary', json.dumps(data)]
            output = docker(*compose, 'exec', '-T', 'web', *command)
            body, separator, status = output.rpartition('\n')
            if not separator: body, status = '', output
            if int(status) != expect: raise RuntimeError('Estado HTTP inesperado: ' + status)
            return json.loads(body) if body else None
        def metric():
            body = inside('http://ms-notificaciones:8086/actuator/metrics/sigoc.notificaciones.envios?tag=estado:FALLIDO', env['ENSAYO_NOTIFICACIONES_KEY'])
            return body['measurements'][0]['value']
        try:
            if not args.sin_build:
                print('Construyendo las cuatro imágenes...', flush=True)
                construir()
            docker(*compose, 'up', '-d', '--wait', '--wait-timeout', '240', timeout=360)
            for service in ['mysql', 'web', 'ms-inteligencia', 'ms-notificaciones', 'ms-analitica']:
                ready(service)
            mark('cinco_contenedores_saludables')
            published = docker(*compose, 'port', 'web', '10000')
            context = ssl.create_default_context(cafile=str(tls / 'server.crt'))
            with urllib.request.urlopen('https://' + published + '/actuator/health', context=context, timeout=10) as response:
                assert json.load(response)['status'] == 'UP'
            mark('web_https_certificado_validado')
            inside('http://ms-notificaciones:8086/actuator/metrics', expect=401)
            assert metric() == 0
            mark('metricas_privadas_sin_datos_personales')
            response = inside('http://ms-analitica:8087/api/v1/riesgo-atraso', env['ENSAYO_ANALITICA_KEY'],
                              {'muestras': [{'id': 'ensayo', 'tiempo': 0.5, 'brecha': 0.2, 'asistencia': 0.9, 'lluvia': 0}]})
            assert len(response['resultados']) == 1
            mark('contrato_analitica_en_red_interna')
            cid = docker(*compose, 'ps', '--quiet', 'ms-notificaciones')
            volume = next(v['Name'] for v in json.loads(docker('inspect', cid))[0]['Mounts'] if v['Destination'] == '/app/data')
            docker(*compose, 'stop', '--timeout', '30', 'ms-notificaciones')
            sql = "INSERT INTO envio(sujeto,clave,texto,estado,intentos,proximo_intento,creado) VALUES('usuario:999','ensayo-recuperacion','DATO SINTETICO','FALLIDO',5,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)"
            image = 'sigoc-ensayo-notificaciones:validacion'
            docker('run', '--rm', '--user', '10001:10001', '--mount', 'type=volume,source=' + volume + ',target=/app/data',
                   '--entrypoint', 'java', image, '-Dloader.main=org.h2.tools.Shell', '-cp', '/app/app.jar',
                   'org.springframework.boot.loader.launch.PropertiesLauncher', '-url', 'jdbc:h2:file:/app/data/notificaciones',
                   '-user', 'sa', '-password', '', '-sql', sql)
            docker(*compose, 'start', 'ms-notificaciones')
            ready('ms-notificaciones')
            assert metric() == 1
            mark('dato_sintetico_persistente_y_alerta_de_cola')
            backup = temporary / 'notificaciones.sigocbak'
            backup_script = str(ROOT / 'scripts/operaciones/respaldo-notificaciones.ps1')
            run([pwsh, '-NoProfile', '-File', backup_script, '-Accion', 'Crear', '-Archivo', str(backup),
                 '-ComposeFile', str(ROOT / 'compose.ensayo.yaml'), '-Proyecto', project])
            ready('ms-notificaciones')
            assert metric() == 1
            assert b'DATO SINTETICO' not in backup.read_bytes()
            mark('respaldo_cifrado_y_reinicio_del_origen')
            tampered = temporary / 'alterado.sigocbak'
            altered = bytearray(backup.read_bytes()); altered[-1] ^= 1; tampered.write_bytes(altered)
            result = run([pwsh, '-NoProfile', '-File', backup_script, '-Accion', 'Restaurar', '-Archivo', str(tampered),
                          '-NuevoVolumen', restored], check=False)
            assert result.returncode != 0
            assert restored not in docker('volume', 'ls', '--format', '{{.Name}}').splitlines()
            mark('respaldo_alterado_rechazado_sin_crear_volumen')
            run([pwsh, '-NoProfile', '-File', backup_script, '-Accion', 'Restaurar', '-Archivo', str(backup), '-NuevoVolumen', restored])
            # La restauración sobre un volumen existente se rechaza sin modificarlo.
            result = run([pwsh, '-NoProfile', '-File', backup_script, '-Accion', 'Restaurar', '-Archivo', str(backup),
                          '-NuevoVolumen', restored], check=False)
            assert result.returncode != 0
            docker(*restore_compose, 'up', '-d', '--no-deps', 'ms-notificaciones')
            ready('ms-notificaciones')
            assert metric() == 1
            mark('restauracion_en_volumen_nuevo_con_datos_verificados')
            docker(*compose, 'up', '-d', '--no-deps', 'ms-notificaciones')
            ready('ms-notificaciones')
            assert metric() == 1
            mark('reversion_al_volumen_original_sin_perdida')
            report['passed'] = True
        except Exception as error:
            report['error'] = redact(str(error))
            print('FALLO: ' + report['error'], flush=True)
        finally:
            logs = docker(*compose, 'logs', '--no-color', '--tail', '120', check=False)
            args.output.parent.mkdir(parents=True, exist_ok=True)
            args.output.with_suffix('.log').write_text(redact(logs), encoding='utf8')
            try:
                docker(*compose, 'down', '--volumes', '--remove-orphans', '--timeout', '30', timeout=120)
                if restored in docker('volume', 'ls', '--format', '{{.Name}}').splitlines():
                    docker('volume', 'rm', restored)
                remaining = docker('ps', '--all', '--filter', 'label=com.docker.compose.project=' + project, '--format', '{{.ID}}')
                assert not remaining
                report['limpieza'] = True
            except Exception as error:
                report['limpieza_error'] = redact(str(error))
                report['passed'] = False
            args.output.write_text(json.dumps(report, ensure_ascii=False, indent=2) + '\n', encoding='utf8')
    return 0 if report['passed'] and report['limpieza'] else 1

if __name__ == '__main__':
    raise SystemExit(main())
