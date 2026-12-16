---
name: lt
description: Wizard that walks one LeetCode task through the whole lt-* workflow in a single conversation — lt-init, a timed lt-stat attempt, waiting for the user's idea and implementation, lt-ref when they give up, lt-check, lt-stat stop, lt-ref and lt-close — asking at each step. Auto-fills the analysis and implementation times. Invoke as /lt N (e.g. /lt 3333).
argument-hint: N
---

# lt — workflow wizard

Drives one task from scaffold to close by calling the other `lt-*` skills in order and asking the user at each decision
point. The wizard does no solving, checking or filing itself: each step is the existing skill, invoked with the Skill
tool (`lt-init`, `lt-stat`, `lt-ref`, `lt-check`, `lt-close`, argument `N` or `start N` / `stop N`). The flow is drawn
in
`skills/lt-skills.drawio`; keep the two in sync.

This skill runs **inline** (no fork): it has to ask questions and wait for the user.

## Arguments

`$ARGUMENTS` is `N`, the LeetCode number — **required**. Missing or not a number → stop with the usage `/lt N`. The
wizard
never picks a task by itself.

## Rules

- **The user may cancel at every step** — `pause` at a wait step, cancel/no at any question, or just stopping. Then end
  the wizard immediately and leave every artifact as it is (task file, open stat-comment, reference). There is **no
  resume**: say which state the task is in and which single `lt-*` commands carry on from there (e.g. "attempt still
  timed — `/lt-check N`, then `/lt-stat stop N`, `/lt-close N`").
- **No spoilers.** Before `lt-stat stop` has written its line, the wizard itself says nothing beyond what the called
  skills print: no difficulty, tags, category, hints or complexity targets. Never hint at the solution while waiting —
  if the user asks for help, offer the `gave up` path (it runs `/lt-ref`).
- **Never edit the task file**, with one exception: the values of the hand-filled stat-comment fields `analysis`,
  `solution-complexity`, `implementation` and `self-result` (see *Stat-comment fields*). Everything else is done by the
  called skills.
- **No git writes.** Never stage or commit.
- **A called skill that stops with an error ends the wizard.** Relay its message, leave everything as it is, and say how
  to continue by hand. The one exception is `lt-check` (step 8): a failure there is the "check failed" branch.
- **Ask with AskUserQuestion**, one question per decision. If the user answers with free text ("Other"), deal with it
  briefly within the rules above and ask the same question again.

## Helpers

- **Task file**: N zero-padded to 4 → `find test/leetcode -maxdepth 1 -name 'I####*.kt'` (root only, never a closed
  copy).
- **Reference present**: the task file contains `fun referenceSolution`.
- **Attempt function**: the function directly below the `// lt-stat {` … `// }` block (past any KDoc/annotations).
- **Durations** are written like the stat-comment examples: `25m`, `1h 5m` (whole minutes, at least `1m`). Compute them
  from local time, `date '+%Y-%m-%d %H:%M'` and `date -d '<timestamp>' +%s`.

### Stat-comment fields

The wizard may set these values in the open stat-comment, changing only the text between the quotes of that one line —
the block's other lines, comments and layout stay byte-identical:

| Field            | When                                                                                                                      | Value                                                     |
|------------------|---------------------------------------------------------------------------------------------------------------------------|-----------------------------------------------------------|
| `analysis`       | the user leaves the analysis wait (step 5) with `done` or `gave up`, and it is blank                                      | now − `started-at`                                        |
| `implementation` | the user answers `done` at the implementation wait (step 7), and it is blank or was set by the wizard earlier in this run | now − (`started-at` + `analysis`)                         |
| `self-result`    | right before `lt-stat stop`, and it is blank                                                                              | `done`, `partial` or `gave up` — given at each stop below |

- A value the **user** typed is never overwritten. Remember in this conversation which values the wizard wrote, so a
  later `done` (after a fix loop) can refresh its own `implementation`.
- If `analysis` holds a value you can't turn into minutes, don't guess — leave `implementation` blank (`lt-stat stop`
  asks for it).
- `solution-complexity` is the user's answer (step 6); write it only if they give one.
- After each edit, re-read the block and check it still parses as `lt-stat stop` expects.

## Steps

### 1. Existing open task?

- Look for the task file. **None** → step 2.
- **Exists** → show its path (and whether it holds an open stat-comment or a reference) and ask **cancel / replace**:
    - `cancel` → end.
    - `replace` → warn that the file is deleted with everything in it (an open lt-stat attempt is discarded, nothing is
      logged), `rm` the root file — only that file — then step 2.

### 2. Scaffold

Invoke `lt-init` with `N`. Relay its report (path, signature, cases, "a closed copy exists" if it says so).

### 3. Ready to start?

Ask "Ready to start the timed attempt?" — `yes` / `no`.

- `yes` → step 4.
- `no` → ask "Prepare a reference now (interview prep)?" — `yes` → invoke `lt-ref` with `N`, then end; `no` → end.
  Either way the task stays open; say so.

### 4. Start the attempt

Invoke `lt-stat` with `start N`. Relay the function and the start time.

### 5. Wait — idea

Tell the user to think through the approach and come back. Ask "Found the idea?" — `done` / `gave up` / `pause`.

- `done` → fill `analysis`, then step 6.
- `gave up` → fill `analysis`, invoke `lt-ref` with `N` (the attempt stays open, so it is logged with `ref-used: true`),
  then step 7 ("tell user to start implementation").
- `pause` → end (see Rules: cancel).

### 6. Solution complexity

Ask "What complexity do you expect from your idea? (e.g. `count map, O(n) / O(1)`)" as a free-text answer. Write it into
`solution-complexity` if the field is blank; an empty answer leaves it blank (`lt-stat stop` asks again).

### 7. Wait — implementation

Tell the user to implement it in the attempt function (name it and the file). Ask "Implementation finished?" — `done` /
`gave up` / `pause`.

- `done` → fill `implementation`, then step 8.
- `gave up`:
    - **No reference yet** → invoke `lt-ref` with `N`, tell the user to implement it now, and ask this question again.
    - **Reference already present** → set `self-result` to `gave up`, invoke `lt-stat` with `stop N`, then end; the task
      stays open.
- `pause` → end.

### 8. Check

Invoke `lt-check` with `N`. **Passed** = the attempt function now has an `(lt-check)` analysis KDoc directly above it
(lt-check writes it only when every test passes; `lt-stat start` removed any older one). Don't rely on the summary
alone.

- **Passed** → step 9.
- **Not passed** (failing cases, or lt-check stopped because a function doesn't compile) → relay what it reported and
  ask **fix / ref / stop** (offer `ref` only while no reference is present):
    - `fix` → step 7.
    - `ref` → invoke `lt-ref` with `N`, then step 7.
    - `stop` → set `self-result` to `partial`, invoke `lt-stat` with `stop N`, then end; the task stays open.

### 9. Finish

1. Set `self-result` to `done`, invoke `lt-stat` with `stop N` (it asks for any still-blank fields and reports the
   logged
   line — the spoiler rule ends here).
2. **No reference yet** → invoke `lt-ref` with `N`, so the user can compare their solution with the reference. Skip it
   if
   one is present.
3. Invoke `lt-close` with `N`.
4. End with a short recap: the logged attempt (tests, time, self-result), where the file was filed, and that nothing was
   staged or committed.
