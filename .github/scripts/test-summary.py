#!/usr/bin/env python3
"""Write a Markdown test and coverage summary for the GitHub Actions run page.

Reads the Surefire XML reports and the JaCoCo XML report that Maven already produces. Uses only the
Python standard library, so the workflow needs no third-party action.

Usage: test-summary.py [surefire_dir] [jacoco_xml]
Output goes to $GITHUB_STEP_SUMMARY when set, otherwise to stdout.
"""
import glob
import os
import sys
import xml.etree.ElementTree as ET

MAX_FAILURES_SHOWN = 20


def cell(text, limit=160):
    """Make text safe for a Markdown table cell."""
    text = " ".join((text or "").split()).replace("|", "\\|")
    return text if len(text) <= limit else text[: limit - 1] + "…"


def read_tests(surefire_dir):
    suites, failures = [], []
    for path in sorted(glob.glob(os.path.join(surefire_dir, "TEST-*.xml"))):
        root = ET.parse(path).getroot()
        suites.append((
            root.get("name", os.path.basename(path)),
            int(root.get("tests", 0)),
            int(root.get("failures", 0)),
            int(root.get("errors", 0)),
            int(root.get("skipped", 0)),
            float(root.get("time", 0)),
        ))
        for case in root.iter("testcase"):
            bad = case.find("failure")
            if bad is None:
                bad = case.find("error")
            if bad is not None:
                failures.append((case.get("classname", "?"), case.get("name", "?"), bad.get("message", "")))
    return suites, failures


def read_coverage(jacoco_xml):
    if not os.path.isfile(jacoco_xml):
        return None
    result = {}
    for counter in ET.parse(jacoco_xml).getroot().findall("counter"):
        kind = counter.get("type")
        if kind in ("LINE", "BRANCH"):
            missed, covered = int(counter.get("missed")), int(counter.get("covered"))
            total = missed + covered
            result[kind] = (covered, total, 100.0 * covered / total if total else 100.0)
    return result


def render(surefire_dir, jacoco_xml):
    suites, failures = read_tests(surefire_dir)
    out = ["## Test results", ""]
    if not suites:
        out += ["No test reports found. The build most likely failed before the tests ran. See the build log.", ""]
    else:
        tests = sum(s[1] for s in suites)
        failed = sum(s[2] + s[3] for s in suites)
        skipped = sum(s[4] for s in suites)
        passed = tests - failed - skipped
        icon = "✅" if failed == 0 else "❌"
        out += [f"{icon} **{passed} passed**, {failed} failed, {skipped} skipped, {tests} total", ""]
        if failures:
            out += ["### Failures", "", "| Test | Message |", "|---|---|"]
            for cls, name, msg in failures[:MAX_FAILURES_SHOWN]:
                out.append(f"| `{cell(cls.rsplit('.', 1)[-1] + '.' + name, 100)}` | {cell(msg)} |")
            if len(failures) > MAX_FAILURES_SHOWN:
                out.append(f"| … | {len(failures) - MAX_FAILURES_SHOWN} more failures. See the build log. |")
            out.append("")
        out += ["<details><summary>By test class</summary>", "",
                "| Class | Tests | Failed | Skipped | Time (s) |", "|---|---:|---:|---:|---:|"]
        for name, t, f, e, s, secs in suites:
            out.append(f"| {cell(name.rsplit('.', 1)[-1], 80)} | {t} | {f + e} | {s} | {secs:.2f} |")
        out += ["", "</details>", ""]

    coverage = read_coverage(jacoco_xml)
    out += ["## Coverage (gate: 90% line and branch)", ""]
    if coverage is None:
        out += ["No JaCoCo report found.", ""]
    else:
        out += ["| Type | Covered | Total | % |", "|---|---:|---:|---:|"]
        for kind in ("LINE", "BRANCH"):
            if kind in coverage:
                covered, total, pct = coverage[kind]
                out.append(f"| {kind.title()} | {covered} | {total} | {pct:.1f}% |")
        out.append("")
    return "\n".join(out) + "\n"


def main(argv):
    surefire_dir = argv[1] if len(argv) > 1 else "target/surefire-reports"
    jacoco_xml = argv[2] if len(argv) > 2 else "target/site/jacoco/jacoco.xml"
    text = render(surefire_dir, jacoco_xml)
    target = os.environ.get("GITHUB_STEP_SUMMARY")
    if target:
        with open(target, "a", encoding="utf-8") as fh:
            fh.write(text)
    else:
        sys.stdout.write(text)
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
