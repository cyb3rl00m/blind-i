"""Prints unit-test and lint totals from Gradle XML reports into the CI log and job summary."""
import glob
import os
import xml.etree.ElementTree as ET

lines = ["## Unit tests", "", "| Suite | Tests | Failures | Errors | Skipped |", "|---|---|---|---|---|"]
totals = [0, 0, 0, 0]
for path in sorted(glob.glob("**/build/test-results/**/TEST-*.xml", recursive=True)):
    s = ET.parse(path).getroot()
    row = [int(s.get(k, 0)) for k in ("tests", "failures", "errors", "skipped")]
    totals = [a + b for a, b in zip(totals, row)]
    lines.append(f"| {s.get('name')} | " + " | ".join(map(str, row)) + " |")
lines.append("| **Total** | " + " | ".join(f"**{t}**" for t in totals) + " |")

lines += ["", "## Lint", "", "| Module | Errors | Warnings |", "|---|---|---|"]
for path in sorted(glob.glob("**/build/reports/lint-results-debug.xml", recursive=True)):
    issues = ET.parse(path).getroot().findall("issue")
    errors = sum(1 for i in issues if i.get("severity") in ("Error", "Fatal"))
    warnings = sum(1 for i in issues if i.get("severity") == "Warning")
    lines.append(f"| {path.split('/build/')[0]} | {errors} | {warnings} |")
    for i in issues:
        loc = i.find("location")
        where = f"{loc.get('file', '').split('/blind-i/')[-1]}:{loc.get('line', '')}" if loc is not None else ""
        print(f"lint {i.get('severity')}: {i.get('id')} {where} {i.get('message')}")

text = "\n".join(lines)
print(text)
summary = os.environ.get("GITHUB_STEP_SUMMARY")
if summary:
    with open(summary, "a") as f:
        f.write(text + "\n")
