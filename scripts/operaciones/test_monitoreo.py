import json
import os
from pathlib import Path
import subprocess
import sys
import threading
import unittest
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

class MonitoreoTest(unittest.TestCase):
    def setUp(self):
        self.modo = 'ok'
        self.headers = []
        padre = self
        class Handler(BaseHTTPRequestHandler):
            def do_GET(self):
                padre.headers.append(self.headers.get('X-Api-Key'))
                if padre.modo == 'redirect':
                    self.send_response(302); self.send_header('Location','/destino'); self.end_headers(); return
                if padre.modo == 'caido':
                    self.send_response(503); self.end_headers(); return
                value = 1 if padre.modo == 'fallidos' and 'estado:FALLIDO' in self.path else 0
                body = json.dumps({'measurements':[{'value':value}]}).encode()
                self.send_response(200); self.send_header('Content-Type','application/json'); self.end_headers(); self.wfile.write(body)
            def log_message(self, *args): pass
        self.server = ThreadingHTTPServer(('127.0.0.1',0),Handler)
        self.thread = threading.Thread(target=self.server.serve_forever)
        self.thread.start()
    def tearDown(self):
        self.server.shutdown(); self.server.server_close(); self.thread.join(3)
        self.assertFalse(self.thread.is_alive())
    def ejecutar(self):
        env = {**os.environ, 'NOTIFICACIONES_CLAVE_INTERNA':'clave-sintetica-del-monitor'}
        result = subprocess.run([sys.executable,str(Path(__file__).with_name('comprobar-colas.py')),
            '--url','http://127.0.0.1:'+str(self.server.server_port)],env=env,capture_output=True,text=True,timeout=10)
        self.assertNotIn(env['NOTIFICACIONES_CLAVE_INTERNA'],result.stdout+result.stderr)
        return result
    def test_detecta_fallos_y_disponibilidad_sin_exponer_la_clave(self):
        self.assertEqual(0,self.ejecutar().returncode)
        self.modo = 'fallidos'; self.assertEqual(1,self.ejecutar().returncode)
        self.modo = 'caido'; self.assertEqual(2,self.ejecutar().returncode)
    def test_no_reenvia_la_clave_en_una_redireccion(self):
        self.modo = 'redirect'
        self.assertEqual(2,self.ejecutar().returncode)
        self.assertEqual(1,len(self.headers))

if __name__ == '__main__': unittest.main()
