"""Cierre de FASE-2 tras clean verify: G0 + G2/G4/G5/G6, sin IT omitidos."""
import argparse
import json
import os
import re
import subprocess
import sys
from pathlib import Path

sys.stdout.reconfigure(encoding="utf-8")
os.environ["PYTHONIOENCODING"] = "utf-8"
root = Path(__file__).resolve().parents[1]
p = argparse.ArgumentParser()
p.add_argument("--verify-log", type=Path, required=True)
p.add_argument("--output", type=Path)
args = p.parse_args()
base = subprocess.run([sys.executable, str(root / "scripts/fase1-gates.py")], cwd=root,
                      capture_output=True, text=True, encoding="utf-8", errors="replace")
if base.returncode:
    print(base.stdout)
    print(base.stderr, file=sys.stderr)
    sys.exit(base.returncode)
result = json.loads(base.stdout)
minimum = {"AlmacenTentativaMySqlIT": 9, "CapturaDurableMySqlIT": 28,
           "ContratosFase1MySqlIT": 16, "ReglasReportesLineaBaseMySqlIT": 3}
actual = {s["name"].rsplit(".", 1)[-1]: s["tests"] for s in result["failsafe"]["suites"]}
result["fase2_missing_or_incomplete"] = {n: {"minimum": c, "actual": actual.get(n, 0)}
                                         for n, c in minimum.items() if actual.get(n, 0) < c}
process_file = root / "target/fase2-crash/procesos.tsv"
processes = []
if process_file.exists():
    for row in process_file.read_text(encoding="utf-8").splitlines():
        pid, code, log = row.split("\t", 2)
        processes.append({"pid": int(pid), "exit": int(code), "log": log, "log_exists": Path(log).is_file()})
result["crash_processes"] = processes
result["crash_restart_verified"] = (len(processes) == 9
                                    and len({x["pid"] for x in processes}) == 9
                                    and sorted(x["exit"] for x in processes) == [0, 0, 0, 0, 0, 71, 72, 73, 74]
                                    and all(x["log_exists"] for x in processes))
# La compatibilidad actual se acredita con pruebas ejecutadas, no con un manifiesto pre-Flyway.
# V3 retira una columna: no se promete compatibilidad binaria con el esquema anterior.
current = {s["name"].rsplit(".", 1)[-1]: s for s in result["failsafe"]["suites"]}
compat = {"scope": "Instalacion Flyway + transicion por BD sombra + integridad/privilegios MySQL reales",
          "clean_and_shadow_executed": current.get("InstalacionFlywayMySqlIT", {}).get("tests", 0) >= 4,
          "sql_and_privileges_executed": current.get("IntegridadFlywayMySqlIT", {}).get("tests", 0) >= 10,
          "hibernate_validate": "spring.jpa.hibernate.ddl-auto=validate" in (root/"src/main/resources/application.properties").read_text(encoding="utf-8"),
          "flyway_versions": sorted(p.name for p in (root/"src/main/resources/db/migration").glob("V*__*.sql"))}
result["expanded_schema_compatibility"] = compat
result["compatibility_verified"] = (compat["clean_and_shadow_executed"] and compat["sql_and_privileges_executed"]
    and compat["hibernate_validate"] and len(compat["flyway_versions"]) >= 3)
log = args.verify_log.read_text(encoding="utf-8", errors="replace")
result["shutdown"] = {"hikari_started": log.count("Shutdown initiated..."),
                      "hikari_completed": log.count("Shutdown completed."),
                      "surefire_exit_timeout": bool(
                          re.search(r"(?i)timeout.{0,100}(?:kill|exit|fork)|kill.{0,100}self|forked VM.{0,100}properly",
                                    log))}
result["verify_success"] = "BUILD SUCCESS" in log and "BUILD FAILURE" not in log
result["benchmark"] = re.findall(r"(?m)^.*\[RNF-04 MySQL 8 REAL\].*$", log)
result["scope"] = "G0 + G2/G4/G5/G6 de FASE-2; captura y recuperacion ensayadas en MySQL efimero."
result["production_mode"] = "Flujo externo unico con persistencia de tentativas; no existe selector LEGACY/DURABLE."
result[
    "known_delta"] = "Carrera previa asistencia/cierre: docs/fase-1/deltas.md. SQL de Curva S conservado bajo contraste por proposito."
result["passed"] = (result["passed"] and not result["fase2_missing_or_incomplete"]
                    and result["crash_restart_verified"] and result["compatibility_verified"] and result[
                        "verify_success"]
                    and not result["shutdown"]["surefire_exit_timeout"] and result["shutdown"]["hikari_started"] > 0
                    and result["shutdown"]["hikari_started"] == result["shutdown"]["hikari_completed"]
                    and len(result["benchmark"]) == 2)
text = json.dumps(result, ensure_ascii=False, indent=2) + "\n"
if args.output:
    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text(text, encoding="utf-8")
print(text)
sys.exit(0 if result["passed"] else 1)
