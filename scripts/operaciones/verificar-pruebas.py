"""Rechaza una verificación vacía, fallida o con pruebas omitidas de un servicio."""
import json
from pathlib import Path
import sys
import xml.etree.ElementTree as ET

minimos = {'ms-inteligencia': 53, 'ms-notificaciones': 21, 'ms-analitica': 10}
servicio = sys.argv[1]
if servicio not in minimos:
    raise SystemExit('Servicio no reconocido')
files = list((Path(servicio) / 'target/surefire-reports').glob('TEST-*.xml'))
counts = {key: 0 for key in ['tests', 'failures', 'errors', 'skipped']}
for file in files:
    suite = ET.parse(file).getroot()
    for key in counts: counts[key] += int(suite.get(key, 0))
print(json.dumps({'servicio': servicio, **counts}))
raise SystemExit(0 if files and counts['tests'] >= minimos[servicio] and all(counts[k] == 0 for k in ['failures','errors','skipped']) else 1)
