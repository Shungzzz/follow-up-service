"""Publish a JUnit summary and detect missing tests or accidental skips in CI."""

import argparse
import os
import sys
from collections import Counter, defaultdict
from pathlib import Path
from xml.etree import ElementTree as ET


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("directory", type=Path)
    parser.add_argument("suites", nargs="+", help="Required test class names")
    parser.add_argument("--expected-skip", help="One Class.method that must be skipped")
    args = parser.parse_args()

    counts = defaultdict(Counter)
    skips = []
    issues = []
    for report in sorted(args.directory.glob("TEST-*.xml")):
        try:
            suite = ET.parse(report).getroot()
        except (ET.ParseError, OSError):
            issues.append("An XML test report could not be read.")
            continue
        for case in suite.iter("testcase"):
            name = case.get("classname", suite.get("name", "")).rsplit(".", 1)[-1]
            method = case.get("name", "").split("(", 1)[0]
            if case.find("error") is not None:
                outcome = "errors"
            elif case.find("failure") is not None:
                outcome = "failed"
            elif case.find("skipped") is not None:
                outcome = "skipped"
                skips.append(f"{name}.{method}")
            else:
                outcome = "passed"
            counts[name][outcome] += 1

    totals = sum(counts.values(), Counter())
    if not totals:
        issues.append("No JUnit test cases found. Check the task and report path.")
    for name in args.suites:
        if not counts[name]:
            issues.append(f"Missing test suite: {name}")
        elif not counts[name]["passed"]:
            issues.append(f"No passing tests in {name}.")
    if totals["errors"] or totals["failed"]:
        issues.append("Tests failed. Inspect the job log and the report artifact.")
    if skips != ([args.expected_skip] if args.expected_skip else []):
        issues.append("Unexpected skip list. Check the XML reports and test conditions.")

    rows = ["### Test results", "", "| Suite | Passed | Failed | Errors | Skipped |",
            "|---|---:|---:|---:|---:|"]
    for suite in args.suites:
        c = counts[suite]
        rows.append(f"| {suite} | {c['passed']} | {c['failed']} | {c['errors']} | {c['skipped']} |")
    other = sum((c for n, c in counts.items() if n not in args.suites), Counter())
    if other:
        rows.append(f"| Other suites | {other['passed']} | {other['failed']} | {other['errors']} | {other['skipped']} |")
    rows.append(f"| **Total** | {totals['passed']} | {totals['failed']} | {totals['errors']} | {totals['skipped']} |")
    if args.expected_skip:
        rows.extend(["", f"Expected skip: `{args.expected_skip}`"])
    if issues:
        rows.extend([""] + ["- " + issue for issue in issues])
    summary = "\n".join(rows) + "\n"
    print(summary)
    if os.environ.get("GITHUB_STEP_SUMMARY"):
        with open(os.environ["GITHUB_STEP_SUMMARY"], "a", encoding="utf-8") as output:
            output.write(summary)
    return 1 if issues else 0


if __name__ == "__main__":
    sys.exit(main())
