---
model: sonnet
name: lt-issue-discovery
description: List the open LeetCode tasks in this repo with their lt-* status (attempt running, reference added, user code, checked), and pick the task that fits a given lt-* skill. The other lt-* skills use it when no task number is given. Invoke as /lt-issue-discovery [skill] (e.g. /lt-issue-discovery or /lt-issue-discovery lt-check).
argument-hint: "[lt-ref | lt-check | lt-stat-start | lt-stat-stop | lt-close]"
---

# lt-issue-discovery

Finds the **open tasks** (`test/leetcode/I####*.kt`, root only) and reports each one's status. The work is done by
the script next to this file. Used directly, it shows the open tasks. Used by another `lt-*` skill, it decides which
task the user meant when they gave no `N` (see *Picking a task*).

`/lt-init` and `/lt` always need `N` (they start a new task), so they don't use it.

## Rules

- **Read-only.** Never edits, moves or deletes anything. No git writes.
- **No spoilers.** Report only what the script prints. Never say a closed copy's path or category, the difficulty or
  the tags.

## The script

```bash
python3 .claude/skills/lt-issue-discovery/discover.py [--for SKILL] [--table]
```

It prints JSON `{"tasks": [...], "pick": {...}}`, or a readable list with `--table`. Per task:

| Field                             | Meaning                                                                                                                                                                                                                                                      |
|-----------------------------------|--------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `n`, `file`, `title`              | LeetCode number, path, title from the header KDoc (falls back to the URL slug)                                                                                                                                                                               |
| `stat_open`, `stat_count`         | a `// lt-stat {` block exists, and how many                                                                                                                                                                                                                  |
| `stat_fn`, `started_at`           | the attempt's function and start time (only when there is exactly one block)                                                                                                                                                                                 |
| `ref`                             | a `fun referenceSolution*` exists                                                                                                                                                                                                                            |
| `user_fns`                        | functions wired in `check(...)` (commented-out ones too) except `referenceSolution*`, plus the attempt's function. Each one has `defined`, `wired`, `commented_out`, `todo` (body is a bare `TODO(...)`) and `checked` (`(lt-check)` KDoc directly above it) |
| `user_code`, `checked`            | some user function has a real (non-`TODO`) body; some user function is checked                                                                                                                                                                               |
| `attempt_code`, `attempt_checked` | the same, for the attempt's function only                                                                                                                                                                                                                    |
| `closed_copy`                     | a closed copy exists (never its path)                                                                                                                                                                                                                        |

`--for SKILL` adds `pick`: `{"skill", "rule", "fit": [n…]}`. The fit rules are tiers, most specific first, and the first
tier that matches anything wins:

| SKILL           | Tiers                                                                                                                |
|-----------------|----------------------------------------------------------------------------------------------------------------------|
| `lt-stat-start` | no attempt running                                                                                                   |
| `lt-stat-stop`  | attempt running                                                                                                      |
| `lt-ref`        | 1. attempt running, no reference yet · 2. no reference yet                                                           |
| `lt-check`      | 1. attempt running, its function has code, not checked yet · 2. user code, not checked yet · 3. user code (re-check) |
| `lt-close`      | 1. checked, no attempt running · 2. user code or reference, no attempt running                                       |

The rules live **only** in the script (`FIT`). Change them there and update this table.

## Picking a task

How the other `lt-*` skills find their target when no `N` is given:

1. Run `python3 .claude/skills/lt-issue-discovery/discover.py --for <SKILL>`. For `lt-stat`, use `lt-stat-start` or
   `lt-stat-stop`.
2. **No open tasks** → stop with an error: there are no open tasks (suggest `/lt-init N`).
3. **`fit` is empty** → stop with an error: list the open tasks with their status (`--table`) and say that none fits
   (e.g. "no attempt is running"). Ask the user to pass `N`.
4. **Exactly one** → that is the target. Say which task it is and why (`<n>. <title>` and the rule), then go on.
5. **Several** → ask the user to choose with AskUserQuestion. Offer the fitting tasks as options, labelled
   `<n>. <title>`, with a one-line status as the description (attempt running since…, reference yes/no, checked
   yes/no). If there are more than 4, offer the first 4 and say the user can type another `N` under "Other".
    - **When AskUserQuestion isn't available** (for example, the skill runs as a forked sub-agent and can't ask), stop
      with an error that lists the fitting tasks and asks the user to run the command again with `N`. Never guess
      between them.

## Used directly: `/lt-issue-discovery [SKILL]`

Run the script with `--table` (and `--for SKILL` if one was given) and show its output as is. If a skill was given,
end with the task that skill would pick, or "would ask between …" if several fit, or "none fits".
