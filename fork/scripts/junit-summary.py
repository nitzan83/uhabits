#!/usr/bin/env python3
"""Print JUnit XML totals. Exit 1 on failures or when the count is below --min."""

import argparse
import glob
import sys
import xml.etree.ElementTree as ET


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("roots", nargs="+")
    parser.add_argument("--min", type=int, default=0)
    parser.add_argument("--max-skipped", type=int, default=10**9)
    args = parser.parse_args()

    suites = tests = failures = errors = skipped = 0
    files = []
    for root in args.roots:
        files.extend(glob.glob(root + "/**/*.xml", recursive=True))
        files.extend(glob.glob(root + "/*.xml"))
    seen = set()
    for path in files:
        if path in seen or not path.endswith(".xml"):
            continue
        seen.add(path)
        tree = ET.parse(path)
        node = tree.getroot()
        nodes = [node] if node.tag == "testsuite" else list(node.findall("testsuite"))
        for suite in nodes:
            suites += 1
            tests += int(suite.attrib.get("tests", 0))
            failures += int(suite.attrib.get("failures", 0))
            errors += int(suite.attrib.get("errors", 0))
            skipped += int(suite.attrib.get("skipped", 0))
            for case in suite.findall("testcase"):
                for child in list(case):
                    if child.tag not in ("failure", "error"):
                        continue
                    name = case.attrib.get("classname", "") + "." + case.attrib.get("name", "")
                    message = (child.attrib.get("message") or "").strip()
                    detail = (child.text or "").strip()
                    print(f"{child.tag}: {name}")
                    if message:
                        print(message[:500])
                    elif detail:
                        print(detail[:500])

    print(
        f"suites={suites} tests={tests} failures={failures} "
        f"errors={errors} skipped={skipped}"
    )
    if failures or errors:
        return 1
    if tests < args.min:
        print(f"expected at least {args.min} tests, got {tests}", file=sys.stderr)
        return 1
    if skipped > args.max_skipped:
        print(f"skipped {skipped} > {args.max_skipped}", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
