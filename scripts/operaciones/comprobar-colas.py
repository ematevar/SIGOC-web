"""Sonda para alertar por colas: no envía mensajes ni imprime claves o datos personales."""
import argparse
import json
import math
import os
import urllib.request
import urllib.parse

parser = argparse.ArgumentParser()
parser.add_argument('--url', default='http://127.0.0.1:8086')
parser.add_argument('--max-pendientes', type=int, default=100)
args = parser.parse_args()
key = os.environ.get('NOTIFICACIONES_CLAVE_INTERNA', '')
origen = urllib.parse.urlsplit(args.url)
if origen.scheme not in ('http','https') or not origen.hostname or origen.username or origen.password:
    raise SystemExit('URL de monitoreo no válida')
if not key:
    raise SystemExit('Falta NOTIFICACIONES_CLAVE_INTERNA en la configuración privada')

class SinRedireccion(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        return None

opener = urllib.request.build_opener(SinRedireccion())

def metric(name, query=''):
    request = urllib.request.Request(args.url.rstrip('/') + '/actuator/metrics/' + name + query,
                                     headers={'X-Api-Key': key})
    with opener.open(request, timeout=5) as response:
        value = json.load(response)['measurements'][0]['value']
    if not isinstance(value, (int, float)) or not math.isfinite(value):
        raise ValueError('Métrica no disponible')
    return value

try:
    failed = metric('sigoc.notificaciones.envios', '?tag=estado:FALLIDO')
    pending = metric('sigoc.notificaciones.envios', '?tag=estado:PENDIENTE')
    inbox_failed = metric('sigoc.notificaciones.entrada.fallidos')
    age = metric('sigoc.notificaciones.entrada.antiguedad')
    passed = failed == 0 and inbox_failed == 0 and pending <= args.max_pendientes and age <= 300
    print(json.dumps({'ok': passed, 'envios_fallidos': failed, 'pendientes': pending,
                      'entradas_fallidas': inbox_failed, 'antiguedad_segundos': age}))
    raise SystemExit(0 if passed else 1)
except (OSError, ValueError, KeyError, TypeError):
    print('{"ok":false,"error":"No se pudo consultar el estado operativo"}')
    raise SystemExit(2)
