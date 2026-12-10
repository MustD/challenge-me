package leetcode.math

import leetcode.ProblemTest
import leetcode.args
import leetcode.expects
import leetcode.testCases
import org.junit.jupiter.api.Nested
import kotlin.test.Test

/**
 * 365. Water and Jug Problem  (https://leetcode.com/problems/water-and-jug-problem/)
 *
 * You are given two jugs with capacities x liters and y liters. You have an infinite water supply. Return whether the
 * total amount of water in both jugs may reach target using the following operations:
 * - Fill either jug completely with water.
 * - Completely empty either jug.
 * - Pour water from one jug into another until the receiving jug is full, or the transferring jug is empty.
 *
 * Constraints:
 * - 1 <= x, y, target <= 10^3
 */
typealias I0365 = (Int, Int, Int) -> Boolean

class I0365canMeasureWater {

    @Nested
    inner class Solution : ProblemTest<I0365> {

        override val cases = testCases<I0365>(
            args(3, 5, 4) expects true,
            args(2, 6, 5) expects false,
            args(1, 2, 3) expects true,
            args(1, 1, 1) expects true,             // minimum capacities, one jug full
            args(1, 2, 4) expects false,            // gcd divides target, but exceeds x + y
            args(5, 5, 3) expects false,            // equal jugs: only 0, 5, 10 reachable
            args(6, 9, 1) expects false,            // gcd 3 > 1, small target unreachable
            args(6, 9, 15) expects true,            // target == x + y (fill both)
            args(4, 6, 8) expects true,             // needs water split across both jugs
            args(1000, 1, 999) expects true,        // x > y asymmetry, pour x -> y repeatedly
            args(998, 1000, 999) expects false,     // max-size exhaustive search, gcd 2
            args(997, 1000, 1997) expects true,     // max-size, target at the upper bound
        )

        @Test
        fun test() = check(
            ::canMeasureWater,
            ::referenceSolution,
            ::referenceSolution2,
        )

        /**
         * ## Analysis (lt-check) — verified: 3 official + 9 added cases
         *
         * **Pattern.** Implicit-graph BFS (state-space search): node = `(sX, sY)`, edges = the 6 operations,
         * `visited` set marked on enqueue, early exit on the first state whose total is `target`.
         *
         * ### Time complexity
         * You estimated `O(x·y)` — that is the size of the state *grid*, and it is a valid upper bound, but the
         * BFS never gets near it. Every operation ends with at least one jug **empty or full**: fill → full,
         * empty → empty, pour → source empty *or* destination full. Starting from `(0, 0)`, every reachable state
         * therefore lies on the border of the `(x+1) × (y+1)` grid, so there are at most `2(x+1) + 2(y+1)` of
         * them. Each is dequeued once and does `O(1)` work (6 `visit` calls, each an expected-`O(1)` hash
         * insert), so the real bound is **`O(x + y)` time**, worst case when the target is unreachable and the
         * whole reachable border is exhausted (e.g. `998, 1000, 999`). Best case `O(1)`: `target > x + y` exits
         * before any search.
         *
         * ### Space complexity
         * `visited` and the queue hold only reachable states → **`O(x + y)`** auxiliary space (not `O(x·y)`).
         * Constant factors are not small: each entry is a boxed `State` object in a `LinkedHashSet` node, and
         * `visit` allocates `State(sx, sy)` twice per call. `referenceSolution2` swaps this for a flat
         * `BooleanArray` index `a * (y + 1) + b` — cheaper per state, but it allocates the full `O(x·y)` grid, so
         * yours is actually *asymptotically* leaner in space.
         *
         * Optimal: O(log min(x, y)) time / O(1) space — `target <= x + y && target % gcd(x, y) == 0`
         * (Bézout). Yours does not reach it; it is the general brute force that discovers the same set of totals.
         *
         * ### Correctness notes
         * - Both pour branches are right: `x → y` empties `x` when everything fits (`sX + sY <= y`), otherwise
         *   leaves `sX - (y - sY)` and fills `y`; `y → x` is symmetric. That is `min(source, destRoom)` written as
         *   two cases.
         * - Marking on enqueue (`visited.add` returns `false` for repeats) guarantees termination despite cycles
         *   such as fill-then-empty.
         * - The `target > x + y` guard is not needed for correctness (the search would just fail), but it turns
         *   the `1, 2, 4` class of inputs into an `O(1)` answer.
         * - The goal test is on the *total* `sX + sY`, which is what the problem asks — `4, 6, 8` needs water in
         *   both jugs at once (e.g. `(2, 6)`).
         *
         * ### Alternative approaches
         * - **gcd / Bézout** (`referenceSolution`): every move changes the total by `0, ±x, ±y`, so reachable
         *   totals are multiples of `gcd(x, y)`, capped by `x + y`. `O(log min)` / `O(1)` — strictly better, but it
         *   needs the invariant insight; your BFS needs none and generalises to more jugs or other move sets.
         * - **Border-only walk**: since reachable states are on the border, simulate the single cycle "fill `x`,
         *   pour into `y`, empty `y` when full" and record totals — `O(x + y)` with no hash set at all.
         * - **DFS** instead of BFS: same reachability answer; BFS additionally yields the minimum number of
         *   operations if a follow-up asks for it.
         *
         * ### Parallelism
         * Not worth it. The frontier holds at most a handful of states (the reachable graph is a thin border, close
         * to a path), so level-synchronous parallel BFS would have no width to split, and at `≤ ~4000` states
         * thread start-up dwarfs the work. The gcd answer is `O(log n)` sequential arithmetic — nothing to
         * parallelise.
         *
         * ### Real-world experience
         * State-space BFS with a visited set is the workhorse of model checking (TLA+/TLC, SPIN explore exactly
         * "states + transitions + visited" to prove invariants), puzzle solvers, and game AI. The lesson here
         * transfers directly: the state *grid* is often vastly larger than the *reachable* set, and finding an
         * invariant (here "one jug is always empty or full", or "total ≡ 0 mod gcd") either shrinks the search
         * or replaces it entirely — the same move model checkers make with symmetry/partial-order reduction.
         */
        fun canMeasureWater(x: Int, y: Int, target: Int): Boolean {
            if (target > x + y) return false
            data class State(val sX: Int, val sY: Int)

            val bfsQueue = ArrayDeque<State>()
            val visited = mutableSetOf<State>()
            fun visit(sx: Int, sy: Int) {
                if (visited.add(State(sx, sy))) bfsQueue.addLast(State(sx, sy))
            }
            visit(0, 0)
            while (bfsQueue.isNotEmpty()) {
                (val sX, val sY) = bfsQueue.removeFirst()
                if (sX + sY == target) return true
                // move x->y
                if (sY + sX <= y) visit(0, sY + sX)
                else visit(sX - (y - sY), y)
                // move y->x
                if (sX + sY <= x) visit(sY + sX, 0)
                else visit(x, sY - (x - sX))
                // empty x
                visit(0, sY)
                // empty y
                visit(sX, 0)
                // fill x
                visit(x, sY)
                // fill y
                visit(sX, y)
            }
            return false
        }

        /**
         * ## Reference (lt-ref) — Number theory: Bézout's identity (gcd)
         *
         * **Restatement.** Two jugs of capacities `x` and `y`, unlimited water. Using only "fill a jug", "empty a
         * jug" and "pour one into the other until one is empty or the other is full", can the *combined* amount in
         * both jugs ever equal exactly `target` liters?
         *
         * **Pattern.** This looks like a state-space search — and it *is* one: a state is `(a, b)` = liters in each
         * jug, there are 6 moves from each state, and BFS/DFS over at most `(x+1)·(y+1)` states answers it. But
         * the moves have algebraic structure, so the reachable totals collapse to a one-line number-theory check
         * via **Bézout's identity**: the integers expressible as `p·x + q·y` (with `p, q` any integers) are exactly
         * the multiples of `gcd(x, y)`.
         *
         * ### Intuition
         * Look at the *total* water `a + b`. Every move changes it by `+x`, `-x`, `+y`, `-y` or `0`
         * (pouring between jugs only moves water around; filling/emptying a jug that is full/empty adds or removes
         * a whole jug — and it can be shown any non-trivial fill/empty is reachable as a full-jug step). So every
         * reachable total is some `p·x + q·y`, hence a multiple of `g = gcd(x, y)`. Conversely, pour-fill cycling
         * (keep filling `x`, pouring into `y`, emptying `y` whenever full) walks through every multiple of `g` in
         * `0..x+y`. Since both jugs together hold at most `x + y`, the answer is:
         * `target <= x + y && target % gcd(x, y) == 0`.
         *
         * ### Core concepts
         * - **Invariant of a process** — a quantity that every move preserves (here: "total is a multiple of
         *   `g`"). Finding an invariant proves what is *unreachable*; it is the standard way to kill a search.
         * - **Bézout's identity** — `{p·x + q·y | p, q ∈ ℤ} = g·ℤ` with `g = gcd(x, y)`. It turns "which
         *   combinations of `x` and `y` can I make?" into a divisibility test.
         * - **Euclid's algorithm** — `gcd(a, b) = gcd(b, a mod b)`, `gcd(a, 0) = a`; `O(log min(a, b))` steps.
         * - **Capacity bound** — the algebra allows any multiple of `g`, but physics caps the total at `x + y`.
         *   Algebraic reachability plus a physical bound is a recurring shape (coin/stamp, clock arithmetic).
         * - **State-space BFS** as the fallback — when no invariant is visible, model `(a, b)` as graph nodes and
         *   the 6 operations as edges; it is the safe, general approach and a good cross-check.
         *
         * ### Approach
         * 1. If `target > x + y`, return `false` — the two jugs can't hold that much.
         * 2. Compute `g = gcd(x, y)` with Euclid's algorithm.
         * 3. Return `target % g == 0`.
         *
         * ### Complexity
         * O(log min(x, y)) time / O(1) space
         * - Time: Euclid's algorithm halves the operands at least every two steps.
         * - Space: a few integers. (The BFS alternative is `O(x·y)` time and space.)
         *
         * ### Common pitfalls
         * - **Forgetting the `x + y` bound** — `x = 1, y = 2, target = 4`: `4` is a multiple of `gcd = 1`, yet
         *   unreachable because both jugs together hold only 3.
         * - **`target` is the total in both jugs**, not the amount in a single jug — so `target == x + y` is
         *   valid (fill both).
         * - **`target == 0`** is trivially reachable (both jugs empty); the constraints exclude it, but the
         *   formula handles it anyway (`0 % g == 0`).
         * - **Modelling moves as `±x, ±y` of a single jug** and searching only in one jug misses totals that need
         *   water split across both.
         * - **BFS without a visited set** loops forever — the state graph has cycles (fill, then empty).
         */
        fun referenceSolution(x: Int, y: Int, target: Int): Boolean {
            if (target > x + y) return false
            tailrec fun gcd(a: Int, b: Int): Int = if (b == 0) a else gcd(b, a % b)
            return target % gcd(x, y) == 0
        }

        /**
         * ## Reference (lt-ref) — Graph search: BFS over the state space
         *
         * **Restatement.** Two jugs of capacities `x` and `y`, unlimited water. Using only "fill a jug", "empty a
         * jug" and "pour one into the other until one is empty or the other is full", can the *combined* amount in
         * both jugs ever equal exactly `target` liters?
         *
         * **Pattern.** **Implicit-graph BFS (state-space search).** There is no graph in the input — you *build* one
         * in your head: a **node** is a full snapshot of the world, here `(a, b)` = liters currently in jug 1 and
         * jug 2; an **edge** is one legal operation that turns one snapshot into another. "Can we ever reach total
         * `target`?" becomes "is any node with `a + b == target` reachable from the start node `(0, 0)`?" — plain
         * graph reachability, which BFS (or DFS) answers. No math needed: the search simply *tries* everything,
         * and a visited set guarantees it tries each state only once.
         *
         * ### Intuition
         * The puzzle feels open-ended ("pour back and forth forever?"), but the world it lives in is **finite**:
         * jug 1 holds `0..x`, jug 2 holds `0..y`, so there are at most `(x+1)·(y+1)` distinct states. Any finite
         * puzzle with deterministic moves is a graph, and "can I get there?" on a graph is BFS. Once you see the
         * jugs as coordinates on an `(x+1) × (y+1)` grid and each operation as a jump between grid cells, the
         * "endless pouring" becomes a bounded flood fill.
         *
         * From a state `(a, b)` there are exactly **6 moves**:
         * - fill jug 1 → `(x, b)`; fill jug 2 → `(a, y)`
         * - empty jug 1 → `(0, b)`; empty jug 2 → `(a, 0)`
         * - pour 1 → 2: move `d = min(a, y - b)` liters (stop when jug 1 is empty *or* jug 2 is full) → `(a - d, b + d)`
         * - pour 2 → 1: move `d = min(b, x - a)` liters → `(a + d, b - d)`
         *
         * Example `x = 3, y = 5, target = 4` — one path through the graph:
         * `(0,0) →fill2 (0,5) →pour2→1 (3,2) →empty1 (0,2) →pour2→1 (2,0) →fill2 (2,5) →pour2→1 (3,4) →empty1 (0,4)`,
         * total 4. You don't have to find this path yourself — BFS explores all states level by level and stops
         * at the first one whose total is `target`.
         *
         * ### Core concepts
         * - **State** — the minimal data that fully describes "where we are". Here `(a, b)`; nothing else (history,
         *   number of moves) affects what you can do next. Choosing the state well is the whole trick of
         *   state-space search.
         * - **Implicit graph** — neighbors are *generated* by applying the operations, never stored in an
         *   adjacency list. Same idea as word-ladder, open-the-lock, sliding puzzles, knight moves.
         * - **Visited set** — the state graph has cycles (fill then empty returns you home). Marking states when
         *   they are *enqueued* makes each one processed once, which both guarantees termination and bounds the
         *   work by the number of states.
         * - **BFS vs DFS** — for pure reachability either works; BFS additionally gives the *minimum number of
         *   operations*, which is what follow-up questions ("fewest steps?") usually ask, and it avoids deep
         *   recursion (stack overflow) on large state spaces.
         * - **State encoding** — `(a, b)` packs into one `Int` as `a * (y + 1) + b`, so the visited set can be a
         *   flat `BooleanArray` instead of a `HashSet<Pair<Int, Int>>` (no boxing, no hashing).
         *
         * ### Approach
         * 1. If `target > x + y`, return `false` immediately — even both jugs full can't hold it (and BFS would
         *    just exhaust the whole space to say the same thing).
         * 2. Create `visited = BooleanArray((x + 1) * (y + 1))` and a queue; enqueue start `(0, 0)`, mark it.
         * 3. Pop `(a, b)`. If `a + b == target`, return `true`.
         * 4. Generate the 6 neighbors listed above; for each one not yet visited, mark it and enqueue it.
         * 5. Queue empty → every reachable state was checked and none had total `target` → return `false`.
         *
         * ### Complexity
         * O(x·y) time / O(x·y) space
         * - Time: each of the `(x+1)·(y+1)` states is dequeued at most once and does `O(1)` work (6 neighbors).
         * - Space: the visited array plus the queue, both bounded by the number of states. With `x, y <= 1000`
         *   that is ~10^6 states — fine. (The gcd solution above is `O(log min(x, y))` / `O(1)`; it is what this
         *   BFS "discovers" by brute force: the reachable totals are exactly the multiples of `gcd(x, y)` up to
         *   `x + y`.)
         *
         * ### Common pitfalls
         * - **No visited set / marking too late** — without it the search loops forever (`(0,0) → (x,0) → (0,0)
         *   → …`). Mark when *enqueuing*, not when dequeuing, or the same state gets enqueued many times.
         * - **Wrong pour amount** — a pour stops at whichever comes first: source empty or destination full, so
         *   it is `min(source, destRoom)`, not "everything" and not "until full".
         * - **Checking a single jug instead of the total** — the goal is `a + b == target`; e.g. `x = 1, y = 2,
         *   target = 3` is only reached at `(1, 2)`.
         * - **Missing the `x + y` early exit** — correct without it, but wastes a full traversal on impossible
         *   inputs.
         * - **Encoding collisions** — `a * y + b` (instead of `a * (y + 1) + b`) maps `(0, y)` and `(1, 0)` to the
         *   same index; the multiplier must be the number of possible `b` values, `y + 1`.
         * - **Recursive DFS** on up to ~10^6 states can overflow the call stack; an explicit queue (or stack) is
         *   safe.
         */
        fun referenceSolution2(x: Int, y: Int, target: Int): Boolean {
            if (target > x + y) return false
            val visited = BooleanArray((x + 1) * (y + 1))
            val queue = ArrayDeque<Int>()

            fun visit(a: Int, b: Int) {
                val key = a * (y + 1) + b
                if (!visited[key]) {
                    visited[key] = true
                    queue.addLast(key)
                }
            }

            visit(0, 0)
            while (queue.isNotEmpty()) {
                val key = queue.removeFirst()
                val a = key / (y + 1)
                val b = key % (y + 1)
                if (a + b == target) return true

                visit(x, b)                 // fill jug 1
                visit(a, y)                 // fill jug 2
                visit(0, b)                 // empty jug 1
                visit(a, 0)                 // empty jug 2
                val toY = minOf(a, y - b)   // pour 1 -> 2
                visit(a - toY, b + toY)
                val toX = minOf(b, x - a)   // pour 2 -> 1
                visit(a + toX, b - toX)
            }
            return false
        }

    }
}
