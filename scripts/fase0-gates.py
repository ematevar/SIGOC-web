"""Comprueba los reportes de verify y JS sin aceptar IT ausentes/omitidos."""
import argparse
import json
import re
import subprocess
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

root = Path(__file__).resolve().parents[1]
parser = argparse.ArgumentParser()
parser.add_argument("--output", type=Path)
args = parser.parse_args()
result = {}
for group, folder in [("surefire", "surefire-reports"), ("failsafe", "failsafe-reports")]:
    suites = []
    for file in sorted((root / "target" / folder).glob("TEST-*.xml")):
        suite = ET.parse(file).getroot()
        suites.append({"name": suite.attrib["name"], **{key: int(suite.attrib.get(key, 0))
                                                        for key in ["tests", "failures", "errors", "skipped"]}})
    result[group] = {"suites": suites, **{key: sum(s[key] for s in suites)
                                          for key in ["tests", "failures", "errors", "skipped"]}}
required = {"ConcurrenciaMySqlInnoDbIT", "RendimientoReportesMySqlIT", "TransaccionesLineaBaseMySqlIT",
            "CapturaInterrumpidaLineaBaseMySqlIT", "ReglasReportesLineaBaseMySqlIT"}
actual = {s["name"].rsplit(".", 1)[-1] for s in result["failsafe"]["suites"] if s["tests"] > 0}
result["missing_mysql_suites"] = sorted(required - actual)
summary_path = root / "target/failsafe-reports/failsafe-summary.xml"
summary = {}
if summary_path.exists():
    xml = ET.parse(summary_path).getroot()
    values = {element.tag.rsplit("}", 1)[-1]: element.text for element in xml}
    summary = {key: int(values.get("completed" if key == "tests" else key, -1))
               for key in ["tests", "failures", "errors", "skipped"]}
result["failsafe_summary"] = summary
result["failsafe_aggregate_matches"] = bool(summary) and all(summary[key] == result["failsafe"][key]
                                                             for key in summary)
node = subprocess.run(
    ["node", "--experimental-vm-modules", "--test", "--test-reporter=tap", "scripts/fase0-frontend.test.cjs"],
    cwd=root, capture_output=True, text=True, encoding="utf-8", errors="replace")
result["frontend"] = {"exit_code": node.returncode, "output": node.stdout + node.stderr}
result["frontend"]["tests"] = int(re.search(r"# tests (\d+)", node.stdout).group(1)) if re.search(r"# tests (\d+)",
                                                                                                  node.stdout) else 0
result["passed"] = (not result["missing_mysql_suites"] and result["failsafe_aggregate_matches"]
                    and node.returncode == 0 and result["frontend"]["tests"] > 0
                    and all(result[g]["tests"] > 0 and all(result[g][k] == 0 for k in ["failures", "errors", "skipped"])
                            for g in ["surefire", "failsafe"]))
text = json.dumps(result, ensure_ascii=False, indent=2) + "\n"
if args.output:
    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text(text, encoding="utf-8")
print(text)
sys.exit(0 if result["passed"] else 1)
