"""Inventario reproducible de fuentes y contratos; no lee secretos ni llama APIs."""
import argparse
import hashlib
import json
import re
import subprocess
from pathlib import Path

root = Path(__file__).resolve().parents[1]
parser = argparse.ArgumentParser()
parser.add_argument("--output", type=Path, required=True)
args = parser.parse_args()


def git(*arguments):
    return subprocess.check_output(["git", *arguments], cwd=root, text=True, encoding="utf-8").strip()


files = sorted(p for p in (root / "src/main").rglob("*") if p.is_file())
files += [root / p for p in ["pom.xml", "mvnw", "mvnw.cmd", ".mvn/wrapper/maven-wrapper.properties"]]
inventory = []
for file in files:
    # Properties are hashed but their values (passwords, URLs, tokens) are never exported.
    inventory.append({"path": file.relative_to(root).as_posix(),
                      "sha256": hashlib.sha256(file.read_bytes()).hexdigest()})

java = root / "src/main/java/com/sigoc/sigoc_web"
contracts = {}
for file in sorted((java / "domain/ports/in").glob("*.java")):
    text = file.read_text(encoding="utf-8")
    contracts[file.stem] = re.findall(r"@OperacionSoloLectura\s+([\s\S]*?);", text)
permissions = (java / "domain/services/PoliticaAcceso.java").read_text(encoding="utf-8")
routes = {}
for file in sorted((java / "infrastructure/controllers").glob("*.java")):
    routes[file.name] = re.findall(r"@(?:Request|Get|Post|Put|Delete|Patch)Mapping(?:\([^\n]*\))?",
                                   file.read_text(encoding="utf-8"))
dtos = {p.name: hashlib.sha256(p.read_bytes()).hexdigest()
        for p in sorted((java / "infrastructure/controllers/dto").glob("*.java"))}
result = {"head": git("rev-parse", "HEAD"),
          "working_tree": git("status", "--short", "--untracked-files=no").splitlines(),
          "files": inventory, "mapping_annotations_source_inventory": routes,
          "readonly_contract_declarations": contracts,
          "permissions": re.findall(r"^\s+([A-Z_]+)\((RolSistema\.[^;]+?)\)[,;]", permissions, re.M),
          "dto_source_hashes": dtos,
          "notes": ["Los mappings son un inventario de anotaciones, no sustituyen el registro MVC real.",
                    "No se exportan valores de properties ni archivos .env.",
                    "El commit y el estado del worktree permiten distinguir cambios previos no incluidos."]}
args.output.parent.mkdir(parents=True, exist_ok=True)
args.output.write_text(json.dumps(result, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
print(f"{len(inventory)} archivos, {len(routes)} controladores -> {args.output}")
