"""Compatibilidad vigente: instalacion Flyway y transicion por BD sombra en MySQL efimero."""
import argparse
import json
import os
from pathlib import Path
import subprocess
import sys
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
p = argparse.ArgumentParser(description=__doc__)
p.add_argument("--java-home", default=os.environ.get("JAVA_HOME"))
p.add_argument("--docker-host", default=os.environ.get("DOCKER_HOST"))
p.add_argument("--output", type=Path, default=ROOT / "target/fase2-compatibilidad.json")
args = p.parse_args()
env = dict(os.environ, PYTHONIOENCODING="utf-8")
if args.java_home:
    env["JAVA_HOME"] = args.java_home
    env["PATH"] = str(Path(args.java_home) / "bin") + os.pathsep + env["PATH"]
if args.docker_host:
    env["DOCKER_HOST"] = args.docker_host
maven = ["cmd.exe", "/d", "/c", "mvnw.cmd"] if os.name == "nt" else ["./mvnw"]
result = subprocess.run([*maven, "-B", "-Dtest=InstalacionFlywayMySqlIT", "test"], cwd=ROOT, env=env)
if result.returncode:
    raise SystemExit(result.returncode)
xml = ROOT / "target/surefire-reports/TEST-com.sigoc.sigoc_web.infrastructure.InstalacionFlywayMySqlIT.xml"
e = ET.parse(xml).getroot()
report = {k: int(e.get(k, 0)) for k in ["tests", "failures", "errors", "skipped"]}
report["scope"] = "MySQL 8.0.36 efimero: Flyway, CLI, fixture y transicion por sombra; JPA validate"
report["passed"] = report["tests"] >= 4 and all(report[k] == 0 for k in ["failures", "errors", "skipped"])
args.output.parent.mkdir(parents=True, exist_ok=True)
args.output.write_text(json.dumps(report, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
print(json.dumps(report, ensure_ascii=False))
raise SystemExit(0 if report["passed"] else 1)
