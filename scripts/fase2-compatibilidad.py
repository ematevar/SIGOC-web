"""Ensayo de expansion sobre el binario anterior; no conecta a una BD productiva."""
import argparse
import hashlib
import json
import os
import re
import subprocess
import xml.etree.ElementTree as ET
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
parser = argparse.ArgumentParser()
parser.add_argument("--base", default="dcef2fb")
parser.add_argument("--java-home", default=os.environ.get("JAVA_HOME"))
parser.add_argument("--docker-host", default=os.environ.get("DOCKER_HOST"))
parser.add_argument("--output", type=Path, default=ROOT / "target/fase2-compatibilidad.json")
args = parser.parse_args()
if not args.java_home:
    raise SystemExit("Indica JAVA_HOME de Java 21 o --java-home.")
java_home = Path(args.java_home)
suffix = ".exe" if os.name == "nt" else ""
java = java_home / "bin" / ("java" + suffix)
javac = java_home / "bin" / ("javac" + suffix)
version = subprocess.check_output([str(javac), "-version"], stderr=subprocess.STDOUT, text=True)
if not re.search(r"javac 21\.", version):
    raise SystemExit("El ensayo requiere Java 21: " + version)
base = subprocess.check_output(["git", "rev-parse", "--verify", args.base + "^{commit}"], cwd=ROOT, text=True).strip()
if not re.fullmatch(r"[0-9a-f]{40}", base):
    raise SystemExit("Base Git invalida.")
report = ROOT / "target/surefire-reports/TEST-com.sigoc.sigoc_web.SigocWebApplicationTests.xml"
if not report.exists():
    raise SystemExit("Ejecuta primero mvnw test para obtener el classpath de las dependencias.")
props = {e.get("name"): e.get("value") for e in ET.parse(report).getroot().find("properties")}
dependencies = [p for p in props["surefire.test.class.path"].split(os.pathsep) if Path(p).suffix.lower() == ".jar"]
work = ROOT / "target/fase2-compatibilidad"
legacy = work / ("legacy-" + base[:12])
helpers = work / "probe-classes"
legacy.mkdir(parents=True, exist_ok=True)
helpers.mkdir(parents=True, exist_ok=True)
archive = work / "legacy.zip"
subprocess.run(["git", "archive", "--format=zip", "--output=" + str(archive), base], cwd=ROOT, check=True)
with zipfile.ZipFile(archive) as z:
    for name in z.namelist():
        if not (legacy / name).resolve().is_relative_to(legacy.resolve()):
            raise SystemExit("Ruta fuera del checkout temporal.")
    z.extractall(legacy)
env = dict(os.environ, JAVA_HOME=str(java_home))
env["PATH"] = str(java_home / "bin") + os.pathsep + env["PATH"]
if args.docker_host:
    env["DOCKER_HOST"] = args.docker_host
maven = ["cmd.exe", "/d", "/c", "mvnw.cmd"] if os.name == "nt" else ["./mvnw"]
compile_log = work / "legacy-compile.log"
with compile_log.open("w", encoding="utf8") as out:
    result = subprocess.run([*maven, "-B", "-DskipTests", "compile"], cwd=legacy, env=env, stdout=out,
                            stderr=subprocess.STDOUT)
if result.returncode:
    raise SystemExit("No compilo el binario anterior; consulta " + str(compile_log))
classpath = os.pathsep.join([str(legacy / "target/classes"), *dependencies, str(helpers)])
source = work / "CompatibilidadAnteriorProbe.java"
source.write_text((ROOT / "src/test/resources/fase3/CompatibilidadAnteriorProbe.java.txt").read_text(encoding="utf8"),
                  encoding="utf8")
subprocess.run([str(javac), "-encoding", "UTF-8", "-cp", classpath, "-d", str(helpers), str(source)], env=env,
               check=True)
migration = ROOT / "sql/sigoc_web_migracion_v4_captura.sql"
run_log = work / "legacy-expanded-schema.log"
with run_log.open("w", encoding="utf8") as out:
    run = subprocess.run(
        [str(java), "-cp", classpath, "com.sigoc.sigoc_web.infrastructure.CompatibilidadAnteriorProbe", str(migration)],
        cwd=work, env=env, stdout=out, stderr=subprocess.STDOUT)
text = run_log.read_text(encoding="utf8", errors="replace")
if run.returncode:
    raise SystemExit("Fallo de compatibilidad; consulta " + str(run_log))
line = next((s for s in text.splitlines() if s.startswith("COMPATIBILITY_RESULT=")), None)
if not line:
    raise SystemExit("El proceso anterior no produjo evidencia de compatibilidad.")
result = json.loads(line.split("=", 1)[1])
result["base"] = base
result["migration_sha256"] = hashlib.sha256(migration.read_bytes().replace(b'\r\n', b'\n')).hexdigest()
digest = hashlib.sha256()
for p in sorted((legacy / "target/classes").rglob("*.class")):
    digest.update(p.relative_to(legacy / "target/classes").as_posix().encode("utf8"))
    digest.update(p.read_bytes())
result["legacy_classes_sha256"] = digest.hexdigest()
result["migration_hash_format"] = "SHA-256 SQL UTF-8 LF"
result[
    "scope"] = "MySQL efimero: esquema de ejecucion del binario anterior, datos sinteticos, expansion aditiva y compra del binario anterior."
args.output.parent.mkdir(parents=True, exist_ok=True)
args.output.write_text(json.dumps(result, ensure_ascii=False, indent=2) + "\n", encoding="utf8")
print(json.dumps(result, ensure_ascii=False, indent=2))
