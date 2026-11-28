#!/usr/bin/env python3
"""Summarize Gradle JUnit XML by module without turning absent tests into PASS."""
import glob
import os
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
MODULES = {
    "core:protocol (Kotlin/JVM)": "core/protocol/build/test-results/test/*.xml",
    "core:bluetooth (Android)": "core/bluetooth/build/test-results/testDebugUnitTest/*.xml",
    "app (Android)": "app/build/test-results/testDebugUnitTest/*.xml",
}

rows = []
for name, pattern in MODULES.items():
    files = sorted(glob.glob(str(ROOT / pattern)))
    counts = {"tests": 0, "failures": 0, "errors": 0, "skipped": 0}
    for filename in files:
        root = ET.parse(filename).getroot()
        for key in counts:
            counts[key] += int(root.attrib.get(key, "0"))
    result = "NOT RUN (no JUnit XML)" if not files else ("PASS" if counts["failures"] == 0 and counts["errors"] == 0 else "FAIL")
    rows.append((name, counts, result))

lines = ["| Test module | Tests | Failures | Errors | Skipped | Result |", "|---|---:|---:|---:|---:|---|"]
for name, counts, result in rows:
    lines.append(f"| {name} | {counts['tests']} | {counts['failures']} | {counts['errors']} | {counts['skipped']} | {result} |")
summary = "\n".join(lines) + "\n"
print(summary, end="")
output = os.environ.get("GITHUB_STEP_SUMMARY")
if output:
    with open(output, "a", encoding="utf-8") as stream:
        stream.write("## Gradle unit test counts\n\n" + summary)
report_dir = Path(os.environ.get("RUNNER_TEMP", "/tmp")) / "pd221-ci-diagnostics"
report_dir.mkdir(parents=True, exist_ok=True)
(report_dir / "test-summary.md").write_text(summary, encoding="utf-8")
