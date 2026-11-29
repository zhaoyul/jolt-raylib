#!/usr/bin/env python3
"""Validate file links embedded in README.org and HACKING.org.

Supported targets:

    [[file:path/to/file.clj::123][line 123]]       numeric line
    [[file:path/to/file.clj::(defn foo][foo]]      literal search anchor
    [[file:path/to/file.clj][file]]                no anchor

Literal anchors are checked with substring search; this keeps links alive when
code moves, unlike hard-coded line numbers.

Usage:
    python3 scripts/check-readme-links.py
"""

from __future__ import annotations

import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
DOCS = [ROOT / "README.org", ROOT / "HACKING.org"]
LINK_RE = re.compile(r"\[\[file:([^\]]+)\]\[([^\]]*)\]\]")


def check(doc: Path) -> tuple[int, int, int, list[str]]:
    text = doc.read_text()
    links = LINK_RE.findall(text)
    problems: list[str] = []
    numeric = 0
    searched = 0

    for target, _desc in links:
        path_str, sep, anchor = target.partition("::")
        path = ROOT / path_str
        if not path.exists():
            problems.append(f"{doc.name}: missing file: {path_str}")
            continue
        if not sep or not anchor:
            continue
        content = path.read_text(errors="replace")
        if anchor.isdigit():
            numeric += 1
            n = int(anchor)
            if not 1 <= n <= len(content.splitlines()):
                problems.append(f"{doc.name}: line out of range: {target}")
            continue
        searched += 1
        if anchor not in content:
            problems.append(f"{doc.name}: anchor not found: {target}")

    print(f"{doc.name}: {len(links)} file links ({numeric} line, {searched} search, "
          f"{len(links) - numeric - searched} plain)")
    return len(links), numeric, searched, problems


def main() -> int:
    problems: list[str] = []
    for doc in DOCS:
        if not doc.exists():
            problems.append(f"missing doc: {doc.name}")
            continue
        _n, _num, _searched, extra = check(doc)
        problems.extend(extra)
    if problems:
        print(f"problems: {len(problems)}")
        for problem in problems:
            print(f"  {problem}")
        return 1
    print("all links resolve")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
