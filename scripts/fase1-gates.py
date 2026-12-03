"""Extiende G0/F0 con los IT obligatorios de FASE-1; ejecutar despues de clean verify."""
import argparse
import json
import subprocess
import sys
from pathlib import Path

root = Path(__file__).resolve().parents[1]
parser = argparse.ArgumentParser()
parser.add_argument("--output", type=Path)
args = parser.parse_args()
base = subprocess.run([sys.executable, str(root / "scripts/fase0-gates.py")], cwd=root,
                      capture_output=True, text=True, encoding="utf-8")
if base.returncode:
    print(base.stdout)
    print(base.stderr, file=sys.stderr)
    sys.exit(base.returncode)
result = json.loads(base.stdout)
minimum = {"ContratosFase1MySqlIT": 15, "GuardasSqlMySqlIT": 12,
           "TransaccionesLineaBaseMySqlIT": 16, "CapturaInterrumpidaLineaBaseMySqlIT": 4}
actual = {s["name"].rsplit(".", 1)[-1]: s["tests"] for s in result["failsafe"]["suites"]}
result["fase1_missing_or_incomplete"] = {name: {"minimum": count, "actual": actual.get(name, 0)}
                                         for name, count in minimum.items() if actual.get(name, 0) < count}
result["passed"] = result["passed"] and not result["fase1_missing_or_incomplete"]
result["scope"] = "G0 y regresion G1/G2/G3 de FASE-1; P14 conserva su caracterizacion de FASE-0."
result[
    "known_delta"] = "Carrera previa asistencia/cierre documentada en docs/fase-1/deltas.md; no se corrige en esta migracion."
text = json.dumps(result, ensure_ascii=False, indent=2) + "\n"
if args.output:
    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text(text, encoding="utf-8")
print(text)
sys.exit(0 if result["passed"] else 1)
