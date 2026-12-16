#!/usr/bin/env python3
"""List open LeetCode tasks (root test/leetcode/I####*.kt) with their lt-* status, as JSON.

Usage:
  discover.py [--repo DIR] [--for SKILL] [--table]

  --repo DIR   repository root (default: git top level, else the current directory)
  --for SKILL  also pick the tasks that fit SKILL: lt-ref, lt-check, lt-stat-start, lt-stat-stop, lt-close
  --table      print a readable table instead of JSON

Spoiler-safe: prints only what the task files themselves hold, plus whether a closed copy exists (never its
path or category).
"""
import argparse
import json
import re
import subprocess
import sys
from pathlib import Path

FUN_RE = re.compile(r"^\s*(?:(?:private|internal|public|inline|tailrec|suspend)\s+)*fun\s+(?:<[^>]*>\s*)?(\w+)\s*\(")
STAT_START_RE = re.compile(r"^\s*//\s*lt-stat\s*\{")
STAT_END_RE = re.compile(r"^\s*//\s*}\s*$")
TITLE_RE = re.compile(r"^\s*\*\s*(\d+)\.\s+(.+?)\s+\(https?://")
STARTED_RE = re.compile(r'"started-at"\s*:\s*"([^"]*)"')


def strip_comments(text: str) -> str:
    text = re.sub(r"/\*.*?\*/", " ", text, flags=re.S)
    return re.sub(r"//[^\n]*", " ", text)


def match_close(text: str, i: int, open_ch: str, close_ch: str) -> int:
    """Index of the bracket closing text[i] (== open_ch); skips string literals. -1 if unbalanced."""
    depth, j, n = 0, i, len(text)
    while j < n:
        c = text[j]
        if text.startswith("//", j):
            k = text.find("\n", j)
            j = n if k < 0 else k + 1
            continue
        if text.startswith("/*", j):
            k = text.find("*/", j + 2)
            j = n if k < 0 else k + 2
            continue
        if c == '"':
            if text.startswith('"""', j):
                k = text.find('"""', j + 3)
                j = n if k < 0 else k + 3
                continue
            j += 1
            while j < n and text[j] != '"':
                j += 2 if text[j] == "\\" else 1
        elif c == "'":
            j += 1
            while j < n and text[j] != "'":
                j += 2 if text[j] == "\\" else 1
        elif c == open_ch:
            depth += 1
        elif c == close_ch:
            depth -= 1
            if depth == 0:
                return j
        j += 1
    return -1


def is_todo_body(src: str, fun_offset: int) -> bool | None:
    """True if the function starting at fun_offset has a bare TODO(...) body; None if it can't be parsed."""
    p = src.find("(", fun_offset)
    q = match_close(src, p, "(", ")")
    if q < 0:
        return None
    rest = src[q + 1:]
    m = re.search(r"[{=]", strip_comments(rest[:400]))
    if not m:
        return None
    # find the same char in the raw text (comments between signature and body are rare; search raw)
    raw_idx = rest.find(m.group(0))
    if m.group(0) == "=":
        expr = strip_comments(rest[raw_idx + 1: raw_idx + 400]).strip()
        return expr.startswith("TODO(")
    start = q + 1 + raw_idx
    end = match_close(src, start, "{", "}")
    if end < 0:
        return None
    body = strip_comments(src[start + 1:end]).strip()
    if not body.startswith("TODO("):
        return False
    close = match_close(body, body.index("("), "(", ")")
    return close == len(body) - 1


def has_lt_check_kdoc(lines: list[str], fun_line: int) -> bool:
    i = fun_line - 1
    while i >= 0 and lines[i].strip().startswith("@"):
        i -= 1
    if i < 0 or not lines[i].strip().endswith("*/"):
        return False
    j = i
    while j >= 0 and "/**" not in lines[j]:
        j -= 1
    return j >= 0 and any("(lt-check)" in l for l in lines[j:i + 1])


def check_refs(src: str) -> list[dict]:
    m = re.search(r"fun\s+test\s*\(\s*\)\s*=\s*check\s*\(", src)
    if not m:
        return []
    start = m.end() - 1
    end = match_close(src, start, "(", ")")
    if end < 0:
        end = len(src)
    refs = []
    for line in src[start + 1:end].splitlines():
        for r in re.finditer(r"::(\w+)", line):
            pre = line[:r.start()]
            refs.append({"name": r.group(1), "commented": "//" in pre})
    return refs


def analyze(path: Path, repo: Path) -> dict:
    src = path.read_text(encoding="utf-8")
    lines = src.splitlines()
    n = int(re.match(r"I(\d{4})", path.name).group(1))

    title = None
    for l in lines[:40]:
        tm = TITLE_RE.match(l)
        if tm:
            title = tm.group(2).strip()
            break
    if title is None:  # older headers: only the URL
        um = re.search(r"leetcode\.com/problems/([\w-]+)", src)
        if um:
            title = um.group(1).replace("-", " ")

    # line offsets for mapping line numbers to text offsets
    offsets, acc = [], 0
    for l in src.splitlines(keepends=True):
        offsets.append(acc)
        acc += len(l)

    funs = {}  # name -> line index (first definition)
    for idx, l in enumerate(lines):
        fm = FUN_RE.match(l)
        if fm and fm.group(1) not in funs:
            funs[fm.group(1)] = idx

    # stat-comment blocks
    stats = []
    i = 0
    while i < len(lines):
        if STAT_START_RE.match(lines[i]):
            j = i + 1
            while j < len(lines) and not STAT_END_RE.match(lines[j]):
                j += 1
            block = "\n".join(lines[i:j + 1])
            fn = None
            for k in range(j + 1, len(lines)):
                fm = FUN_RE.match(lines[k])
                if fm:
                    fn = fm.group(1)
                    break
            sm = STARTED_RE.search(block)
            stats.append({"fn": fn, "started_at": sm.group(1) if sm else None, "line": i + 1})
            i = j + 1
        else:
            i += 1

    refs = check_refs(src)
    names = []
    for r in refs:
        if not r["name"].startswith("referenceSolution") and r["name"] not in names:
            names.append(r["name"])
    for s in stats:
        if s["fn"] and s["fn"] not in names:
            names.append(s["fn"])

    user_fns = []
    for name in names:
        wired = [r for r in refs if r["name"] == name]
        entry = {
            "name": name,
            "defined": name in funs,
            "wired": any(not r["commented"] for r in wired),
            "commented_out": bool(wired) and all(r["commented"] for r in wired),
            "todo": None,
            "checked": False,
        }
        if name in funs:
            entry["todo"] = is_todo_body(src, offsets[funs[name]])
            entry["checked"] = has_lt_check_kdoc(lines, funs[name])
        user_fns.append(entry)

    stat_fn = stats[0]["fn"] if len(stats) == 1 else None
    attempt = next((f for f in user_fns if f["name"] == stat_fn), None)
    closed = [p for p in (repo / "test/leetcode").glob(f"*/I{n:04d}*.kt") if p.parent.name != "utils"]

    return {
        "n": n,
        "file": str(path.relative_to(repo)),
        "title": title,
        "stat_open": bool(stats),
        "stat_count": len(stats),
        "stat_fn": stat_fn,
        "started_at": stats[0]["started_at"] if len(stats) == 1 else None,
        "ref": bool(re.search(r"\bfun\s+referenceSolution", src)),
        "user_fns": user_fns,
        # user code = at least one user function with a real (non-TODO) body
        "user_code": any(f["defined"] and f["todo"] is False for f in user_fns),
        "attempt_code": bool(attempt and attempt["defined"] and attempt["todo"] is False),
        "checked": any(f["checked"] for f in user_fns),
        "attempt_checked": bool(attempt and attempt["checked"]),
        "closed_copy": bool(closed),
    }


# Fit rules: a list of tiers per skill, most specific first. The first non-empty tier is the fit list.
FIT = {
    "lt-stat-start": [
        ("no attempt running", lambda t: not t["stat_open"]),
    ],
    "lt-stat-stop": [
        ("attempt running", lambda t: t["stat_open"]),
    ],
    "lt-ref": [
        ("attempt running, no reference yet", lambda t: t["stat_open"] and not t["ref"]),
        ("no reference yet", lambda t: not t["ref"]),
    ],
    "lt-check": [
        ("attempt running with code, not checked yet",
         lambda t: t["stat_open"] and t["attempt_code"] and not t["attempt_checked"]),
        ("user code, not checked yet", lambda t: t["user_code"] and not t["checked"]),
        ("user code (re-check)", lambda t: t["user_code"]),
    ],
    "lt-close": [
        ("checked, no attempt running", lambda t: not t["stat_open"] and t["checked"]),
        ("user code or reference, no attempt running",
         lambda t: not t["stat_open"] and (t["user_code"] or t["ref"])),
    ],
}


def pick(tasks: list[dict], skill: str) -> dict:
    for label, rule in FIT[skill]:
        fit = [t["n"] for t in tasks if rule(t)]
        if fit:
            return {"skill": skill, "rule": label, "fit": fit}
    return {"skill": skill, "rule": None, "fit": []}


def repo_root(arg: str | None) -> Path:
    if arg:
        return Path(arg).resolve()
    try:
        out = subprocess.run(["git", "rev-parse", "--show-toplevel"], capture_output=True, text=True, check=True)
        return Path(out.stdout.strip())
    except (subprocess.CalledProcessError, FileNotFoundError):
        return Path.cwd()


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--repo")
    ap.add_argument("--for", dest="skill", choices=sorted(FIT))
    ap.add_argument("--table", action="store_true")
    a = ap.parse_args()

    repo = repo_root(a.repo)
    root = repo / "test/leetcode"
    if not root.is_dir():
        print(f"error: {root} not found", file=sys.stderr)
        return 2
    files = sorted(p for p in root.glob("I[0-9][0-9][0-9][0-9]*.kt") if p.is_file())
    tasks = [analyze(p, repo) for p in files]
    result = {"tasks": tasks}
    if a.skill:
        result["pick"] = pick(tasks, a.skill)

    if a.table:
        if not tasks:
            print("no open tasks")
        for t in tasks:
            fns = ", ".join(
                f["name"] + ("" if f["defined"] else "?") + (" (todo)" if f["todo"] else "")
                + (" (checked)" if f["checked"] else "") for f in t["user_fns"]) or "-"
            stat = f"attempt on {t['stat_fn']} since {t['started_at']}" if t["stat_open"] else "no attempt"
            print(f"{t['n']:>4}  {t['title'] or t['file']}\n      {stat}; ref: {'yes' if t['ref'] else 'no'}; "
                  f"fns: {fns}{'; closed copy exists' if t['closed_copy'] else ''}")
        if a.skill:
            p = result["pick"]
            print(f"\nfit for {a.skill}: {p['fit'] or 'none'}" + (f"  ({p['rule']})" if p["rule"] else ""))
    else:
        print(json.dumps(result, indent=2, ensure_ascii=False))
    return 0


if __name__ == "__main__":
    sys.exit(main())
