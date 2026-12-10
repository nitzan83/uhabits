#!/usr/bin/env bash
# Every backticked path or type in docs/ARCHITECTURE.md must exist in the tree.
set -euo pipefail

ROOT=$(cd "$(dirname "$0")/../.." && pwd)
exec python3 - "$ROOT/docs/ARCHITECTURE.md" "$ROOT" <<'PY'
import re
import sys
from pathlib import Path

doc_path = Path(sys.argv[1])
root = Path(sys.argv[2])
text = doc_path.read_text()
tokens = re.findall(r"`([^`]+)`", text)

search_roots = [root / "uhabits-core", root / "uhabits-android", root / "docs"]
files = []
for base in search_roots:
    if not base.exists():
        continue
    for path in base.rglob("*"):
        if not path.is_file():
            continue
        if "build" in path.parts or path.suffix not in {".kt", ".java", ".md", ".kts"}:
            continue
        files.append(path)

blob_cache = {}

def blob(path: Path) -> str:
    if path not in blob_cache:
        blob_cache[path] = path.read_text(errors="ignore")
    return blob_cache[path]

def symbol_exists(name: str) -> bool:
    pattern = re.compile(
        rf"\b(?:class|interface|object|fun|annotation)\s+{re.escape(name)}\b"
    )
    file_pattern = re.compile(rf"(?:^|/){re.escape(name)}\.(?:kt|java)$")
    for path in files:
        if file_pattern.search(path.as_posix()):
            return True
        if pattern.search(blob(path)):
            return True
    return False

checked = []
missing = []
skipped = []

for raw in tokens:
    token = raw.strip().strip(".,;:")
    if not token or token.startswith("http") or token.startswith("./"):
        skipped.append(token)
        continue
    if any(ch in token for ch in " *(){}[]"):
        # Keep a leading type name from Type.member or Type.method().
        head = token.split("(")[0].split(".")[0]
        if re.fullmatch(r"[A-Z][A-Za-z0-9_]+", head):
            token = head
        else:
            skipped.append(raw)
            continue
    path = token.rstrip(".,)")
    if (root / path).exists():
        checked.append(f"path {path}")
        continue
    if path.endswith(".kt") or path.endswith(".kts") or path.endswith(".md"):
        name = Path(path).name
        matches = [p for p in files if p.name == name]
        if matches:
            checked.append(f"file {name}")
            continue
        missing.append(f"path {path}")
        continue
    if "/" in token:
        missing.append(f"path {path}")
        continue
    if re.fullmatch(r"[A-Z][A-Za-z0-9_]+", token):
        if symbol_exists(token):
            checked.append(f"symbol {token}")
        else:
            missing.append(f"symbol {token}")
        continue
    if re.fullmatch(r"[a-z][A-Za-z0-9_]+", token):
        fun_pattern = re.compile(rf"\bfun\s+{re.escape(token)}\b")
        if any(fun_pattern.search(blob(path)) for path in files):
            checked.append(f"fun {token}")
            continue
    if re.fullmatch(r"[a-z][a-z0-9_]*(\.[a-z][a-z0-9_]*)+", token):
        pkg = token.replace(".", "/")
        found_pkg = any(pkg in p.as_posix() for p in files) or any(
            (base / pkg).is_dir() for base in search_roots
        )
        if found_pkg:
            checked.append(f"package {token}")
            continue
        missing.append(f"package {token}")
        continue
    skipped.append(token)

print(f"checked={len(checked)} missing={len(missing)} skipped={len(skipped)}")
for item in checked:
    print(f"ok {item}")
for item in skipped:
    print(f"skip {item}")
for item in missing:
    print(f"MISSING {item}")
sys.exit(1 if missing else 0)
PY
