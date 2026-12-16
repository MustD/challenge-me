#!/usr/bin/env python3
"""Fetch a LeetCode problem from the public GraphQL API, as JSON.

Usage:
  leetcode.py problem N       statement, constraints, follow-up, examples, Kotlin signature
  leetcode.py meta N|SLUG     difficulty and topic tags (SPOILERS: only after /lt-stat stop, or in /lt-close)

`problem` is spoiler-safe by construction: it never requests difficulty, tags, hints or similar questions, so
they never reach the caller's context. Exit code 1 with {"error": ...} when the problem can't be fetched
(unknown number, paid-only, network): fall back to WebSearch/WebFetch then.
"""
import html
import json
import re
import sys
import urllib.request

API = "https://leetcode.com/graphql"


def gql(query: str, variables: dict) -> dict:
    req = urllib.request.Request(
        API,
        data=json.dumps({"query": query, "variables": variables}).encode(),
        headers={"Content-Type": "application/json", "Referer": "https://leetcode.com",
                 "User-Agent": "Mozilla/5.0"},
    )
    with urllib.request.urlopen(req, timeout=20) as r:
        data = json.load(r)
    if data.get("errors"):
        raise RuntimeError(data["errors"][0].get("message", "graphql error"))
    return data["data"]


def slug_for(n: str) -> tuple[str, str]:
    """(slug, title) of the problem whose frontend id is n."""
    q = """query q($k:String){questionList(categorySlug:"",limit:20,skip:0,filters:{searchKeywords:$k})
           {data{questionFrontendId title titleSlug}}}"""
    for item in gql(q, {"k": n})["questionList"]["data"] or []:
        if item["questionFrontendId"] == n:
            return item["titleSlug"], item["title"]
    raise RuntimeError(f"no LeetCode problem with number {n}")


def to_text(fragment: str) -> str:
    """HTML statement → plain text: <sup> becomes ^, list items become '- ', entities unescaped."""
    s = re.sub(r"<sup>(.*?)</sup>", r"^\1", fragment, flags=re.S)
    s = re.sub(r"<sub>(.*?)</sub>", r"_\1", s, flags=re.S)
    s = re.sub(r"<li>\s*", "- ", s)
    s = re.sub(r"<img[^>]*>", "[image]", s)
    s = re.sub(r"<br\s*/?>|</p>|</li>|</pre>", "\n", s)
    s = re.sub(r"<[^>]+>", "", s)
    s = html.unescape(s).replace("\xa0", " ")
    s = re.sub(r"[ \t]+\n", "\n", s)
    return re.sub(r"\n{3,}", "\n\n", s).strip()


def split_sections(text: str) -> dict:
    """Cut the plain-text statement at 'Example 1:', 'Constraints:' and 'Follow-up:'."""
    m_ex = re.search(r"^Example\s*1\s*:", text, flags=re.M)
    m_co = re.search(r"^Constraints\s*:", text, flags=re.M)
    m_fu = re.search(r"^Follow[- ]?up\s*:?", text, flags=re.M | re.I)
    cuts = sorted(m.start() for m in (m_ex, m_co, m_fu) if m)
    first = cuts[0] if cuts else len(text)

    def part(m):
        if not m:
            return ""
        nxt = min([c for c in cuts if c > m.start()], default=len(text))
        return text[m.end():nxt].strip()

    return {
        "statement": text[:first].strip(),
        "examples_text": text[m_ex.start():(min([c for c in cuts if c > m_ex.start()], default=len(text)))].strip()
        if m_ex else "",
        "constraints": [l.strip()[2:].strip() for l in part(m_co).splitlines() if l.strip().startswith("- ")],
        "follow_up": part(m_fu),
    }


def problem(n: str) -> dict:
    slug, title = slug_for(n)
    q = """query q($s:String!){question(titleSlug:$s){questionFrontendId title titleSlug isPaidOnly content
           exampleTestcaseList metaData codeSnippets{langSlug code}}}"""
    d = gql(q, {"s": slug})["question"]
    if not d or not d.get("content"):
        raise RuntimeError(f"problem {n} ({slug}) has no public statement (paid-only?)")
    text = to_text(d["content"])
    sec = split_sections(text)
    meta = json.loads(d.get("metaData") or "{}")
    kotlin = next((c["code"] for c in d.get("codeSnippets") or [] if c["langSlug"] == "kotlin"), None)

    outputs = re.findall(r"^Output\s*:?\s*\n?\s*(\S.*)$", sec["examples_text"], flags=re.M)
    inputs = d.get("exampleTestcaseList") or []
    params = [p["name"] for p in meta.get("params", [])]
    examples = []
    for i, raw in enumerate(inputs):
        examples.append({
            # one line per parameter, in signature order, exactly as LeetCode's runner takes them
            # (design problems: the raw lines — method names, then their arguments)
            "args": raw.split("\n") if "classname" in meta else dict(zip(params, raw.split("\n"))),
            "output": outputs[i].strip() if i < len(outputs) else None,
        })
    return {
        "n": int(d["questionFrontendId"]),
        "title": d["title"],
        "slug": d["titleSlug"],
        "url": f"https://leetcode.com/problems/{d['titleSlug']}/",
        "method": meta.get("name"),
        "kotlin_snippet": kotlin,
        "design_class": "classname" in meta,  # true for "implement the class" problems (constructor + methods)
        "statement": sec["statement"],
        "examples": examples,
        "examples_text": sec["examples_text"],
        "constraints": sec["constraints"],
        "follow_up": sec["follow_up"],
    }


def metadata(key: str) -> dict:
    slug = slug_for(key)[0] if key.isdigit() else key
    q = "query q($s:String!){question(titleSlug:$s){questionFrontendId title difficulty topicTags{name}}}"
    d = gql(q, {"s": slug})["question"]
    if not d:
        raise RuntimeError(f"no LeetCode problem {key}")
    return {"n": int(d["questionFrontendId"]), "title": d["title"], "slug": slug,
            "difficulty": d["difficulty"], "tags": [t["name"] for t in d["topicTags"]]}


def main() -> int:
    if len(sys.argv) != 3 or sys.argv[1] not in ("problem", "meta"):
        print(__doc__, file=sys.stderr)
        return 2
    cmd, key = sys.argv[1], sys.argv[2].strip()
    try:
        if cmd == "problem":
            n = key.lstrip("0") or "0"
            if not n.isdigit():
                raise RuntimeError("problem takes a LeetCode number")
            out = problem(n)
        else:
            out = metadata(key.lstrip("0") if key.isdigit() else key)
    except Exception as e:  # network, unknown number, paid-only, schema change
        print(json.dumps({"error": str(e)}))
        return 1
    print(json.dumps(out, indent=2, ensure_ascii=False))
    return 0


if __name__ == "__main__":
    sys.exit(main())
