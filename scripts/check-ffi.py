#!/usr/bin/env python3
"""Check hand-written FFI bindings against vendored raylib headers.

Three checks, in increasing strictness:

* every (ffi/defcfn foo "BarBaz" ...) points at a BarBaz declared in
  raylib.h / rlgl.h;
* the Clojure symbol is the conventional kebab-case spelling of BarBaz;
* scalar signatures (arity and primitive types) match the C declaration.
  Struct-by-value, callback and opaque-typedef functions are skipped: their
  Jolt signature deliberately differs from the C spelling, and the layout
  literals are checked by Jolt's own ffi/layout at load time.

Header functions we have not bound yet are informational: this course binds a
subset of raylib on purpose.

Usage:
    python3 scripts/check-ffi.py            # summary
    python3 scripts/check-ffi.py --list     # also list unbound header functions
"""

from __future__ import annotations

import argparse
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
HEADERS = [
    ROOT / "vendor/raylib-6.0/src/raylib.h",
    ROOT / "vendor/raylib-6.0/src/rlgl.h",
]
FFI_FILE = ROOT / "src/raylib/ffi.clj"

# The return type may end in one or more pointer stars glued to the function
# name, as in `char *LoadFileText(...)`; capture those stars explicitly.
RLAPI_RE = re.compile(
    r"^\s*RLAPI\s+(?P<ret>.+?)\s*(?P<stars>\**)(?P<name>[A-Za-z_]\w*)"
    r"\s*\((?P<args>.*)\)\s*;\s*$"
)
DEFCFN_RE = re.compile(r'\(ffi/defcfn\s+([A-Za-z0-9_-]+)\s+"([^"]+)"')
KEYWORD_RE = re.compile(r":([A-Za-z0-9_-]+)")

# One header type may be spelled a few ways on the Jolt side. Pointers are
# accepted as :pointer or :string (char* is bound as :string in this course).
SCALAR_TYPES = {
    "void": {":void"},
    "bool": {":bool"},
    "int": {":int"},
    "unsigned int": {":uint"},
    "short": {":short"},
    "unsigned short": {":ushort"},
    "char": {":char"},
    "unsigned char": {":uchar"},
    "float": {":float"},
    "double": {":double"},
    "const char *": {":string", ":pointer"},
    "char *": {":string", ":pointer"},
    "unsigned char *": {":pointer"},
    "const unsigned char *": {":pointer"},
    "void *": {":pointer"},
    "const void *": {":pointer"},
}


def strip_comments(text: str) -> str:
    text = re.sub(r"/\*.*?\*/", "", text, flags=re.DOTALL)
    text = re.sub(r"//[^\n]*", "", text)
    return text


def kebab(name: str) -> str:
    # BeginMode2D -> begin-mode-2d, not begin-mode2-d.
    name = re.sub(r"(?<=[a-z])(?=[23]D\b)", "-", name)
    name = re.sub(r"(?<=[a-z0-9])(?=[A-Z])", "-", name)
    name = re.sub(r"(?<=[A-Z])(?=[A-Z][a-z])", "-", name)
    name = name.lower()
    return re.sub(r"-([23])-d\b", r"-\1d", name)


def normalize_type(raw: str) -> str:
    text = " ".join(raw.replace("const", "").split())
    return text


def split_params(raw: str) -> list[str] | None:
    if not raw.strip():
        return []
    parts: list[str] = []
    depth = 0
    current = ""
    for char in raw:
        if char == "," and depth == 0:
            parts.append(current)
            current = ""
            continue
        if char == "(":
            depth += 1
        elif char == ")":
            depth -= 1
        current += char
    parts.append(current)
    if depth != 0:
        return None
    return parts


def param_type(raw: str) -> str:
    """Drop the parameter name, keeping the type (with its pointer stars)."""
    text = " ".join(raw.split())
    if text.endswith("*"):
        return normalize_type(text)
    pieces = text.split()
    if len(pieces) == 1:
        return text
    # C commonly writes `char *text`: the star belongs to the type here, not
    # to a separate anonymous parameter.
    if pieces[-1].startswith("*"):
        return normalize_type(" ".join(pieces[:-1]) + " " + pieces[-1])
    return " ".join(pieces[:-1])


def header_signatures() -> dict[str, tuple[str, list[str]]]:
    signatures: dict[str, tuple[str, list[str]]] = {}
    for path in HEADERS:
        if not path.exists():
            print(f"error: missing header {path}", file=sys.stderr)
            raise SystemExit(2)
        for raw_line in strip_comments(path.read_text()).splitlines():
            match = RLAPI_RE.match(raw_line.strip())
            if not match:
                continue
            params = split_params(match.group("args"))
            if params is None:
                continue
            # C spells an empty parameter list as `(void)`.
            if params == ["void"]:
                params = []
            types = [param_type(p) for p in params]
            ret = normalize_type(match.group("ret") + match.group("stars"))
            signatures[match.group("name")] = (ret, types)
    return signatures


def matching_close(text: str, start: int, opener: str, closer: str) -> int:
    depth = 0
    for i in range(start, len(text)):
        if text[i] == opener:
            depth += 1
        elif text[i] == closer:
            depth -= 1
            if depth == 0:
                return i
    return -1


def bindings() -> list[tuple[str, str, int, tuple[str, list[str]] | None]]:
    text = FFI_FILE.read_text()
    out = []
    for match in DEFCFN_RE.finditer(text):
        line = text.count("\n", 0, match.start()) + 1
        end = matching_close(text, match.start(), "(", ")")
        form = text[match.start(): end + 1] if end > 0 else ""
        signature = None
        if form and "by-value" not in form and ":struct" not in form:
            open_bracket = form.find("[")
            close_bracket = matching_close(form, open_bracket, "[", "]")
            if open_bracket >= 0 and close_bracket > open_bracket:
                args = [":" + k for k in KEYWORD_RE.findall(form[open_bracket + 1:close_bracket])]
                rest = KEYWORD_RE.findall(form[close_bracket + 1:])
                if rest:
                    signature = (":" + rest[-1], args)
        out.append((match.group(1), match.group(2), line, signature))
    return out


def signature_problem(
    cname: str, signature: tuple[str, list[str]] | None,
    header: tuple[str, list[str]] | None,
) -> str | None:
    if signature is None or header is None:
        return None  # struct/callback/opaque signatures are checked at load time
    jolt_ret, jolt_args = signature
    c_ret, c_args = header
    expected_ret = SCALAR_TYPES.get(c_ret)
    expected_args = [SCALAR_TYPES.get(t) for t in c_args]
    if expected_ret is None or any(e is None for e in expected_args):
        return None  # not a scalar-only C signature
    if jolt_ret not in expected_ret:
        return f"return {jolt_ret}, C {c_ret}"
    if len(jolt_args) != len(expected_args):
        return f"arity {len(jolt_args)}, C {len(expected_args)}"
    for index, (actual, allowed) in enumerate(zip(jolt_args, expected_args)):
        if actual not in allowed:
            return f"arg {index + 1} {actual}, C {c_args[index]}"
    return None


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--list", action="store_true", help="list unbound header functions")
    args = parser.parse_args()

    signatures = header_signatures()
    bound = bindings()
    broken: list[tuple[int, str, str]] = []
    mismatched: list[tuple[int, str, str, str]] = []
    bad_signatures: list[tuple[int, str, str]] = []
    checked = 0

    for sym, cname, line, signature in bound:
        if cname not in signatures:
            broken.append((line, sym, cname))
        expected = kebab(cname)
        if sym != expected:
            mismatched.append((line, sym, cname, expected))
        problem = signature_problem(cname, signature, signatures.get(cname))
        if problem:
            bad_signatures.append((line, sym, problem))
        elif signature is not None and cname in signatures:
            checked += 1

    unbound = sorted(name for name in signatures if name not in {cname for _, cname, _, _ in bound})

    print(f"headers: {len(signatures)} RLAPI functions")
    print(f"bindings: {len(bound)} ffi/defcfn forms ({checked} scalar signatures checked)")
    print(f"unbound header functions: {len(unbound)} (informational)")

    if broken:
        print("\nbindings whose C symbol is not in raylib.h / rlgl.h:")
        for line, sym, cname in broken:
            print(f"  src/raylib/ffi.clj:{line}  {sym} -> {cname}")

    if mismatched:
        print("\nbindings whose Clojure name is not conventional kebab-case:")
        for line, sym, cname, expected in mismatched:
            print(f"  src/raylib/ffi.clj:{line}  {sym} for {cname} (expected {expected})")

    if bad_signatures:
        print("\nbindings with a scalar signature that differs from the header:")
        for line, sym, problem in bad_signatures:
            print(f"  src/raylib/ffi.clj:{line}  {sym}: {problem}")

    if args.list and unbound:
        print("\nunbound header functions:")
        for name in unbound:
            print(f"  {name}")

    return 1 if broken or mismatched or bad_signatures else 0


if __name__ == "__main__":
    raise SystemExit(main())
