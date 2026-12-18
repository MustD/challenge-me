package leetcode.sliding_window

import leetcode.ProblemTest
import leetcode.args
import leetcode.expects
import leetcode.testCases
import org.junit.jupiter.api.Nested
import kotlin.test.Test

/**
 * 3208. Alternating Groups II  (https://leetcode.com/problems/alternating-groups-ii/)
 *
 * There is a circle of red and blue tiles. You are given an array of integers colors and an integer k. The color of
 * tile i is represented by colors[i]:
 * - colors[i] == 0 means that tile i is red.
 * - colors[i] == 1 means that tile i is blue.
 *
 * An alternating group is every k contiguous tiles in the circle with alternating colors (each tile in the group
 * except the first and last one has a different color from its left and right tiles).
 *
 * Return the number of alternating groups.
 *
 * Note that since colors represents a circle, the first and the last tiles are considered to be next to each other.
 *
 * Constraints:
 * - 3 <= colors.length <= 10^5
 * - 0 <= colors[i] <= 1
 * - 3 <= k <= colors.length
 */
typealias I3208 = (IntArray, Int) -> Int

class I3208numberOfAlternatingGroups {

    @Nested
    inner class Solution : ProblemTest<I3208> {

        override val cases = testCases<I3208>(
            args("[0,1,0,1,0]", 3) expects 3,
            args("[0,1,0,0,1,0,1]", 6) expects 2,
            args("[1,1,0,1]", 4) expects 0,
            args("[0,0,0]", 3) expects 0,                      // min size, all equal
            args("[0,1,0]", 3) expects 1,                      // min size, odd circle: only one start works
            args("[0,0,1]", 3) expects 1,                      // the only group wraps around the end
            args("[0,1,0,1]", 3) expects 4,                    // fully alternating even circle: every start counts
            args("[0,1,0,1,0,1]", 6) expects 6,                // k = n on a fully alternating circle
            args("[0,1,0,1,1,0,1,0,0]", 4) expects 2,          // two separate runs: each contributes len - k + 1
            args("[1,0,1,1,0,1,0]", 3) expects 5,              // one run crossing the array boundary
            args("[0,1,0,1,0]", 5) expects 1,                  // k = n on an odd circle: only the seam-free start
            args("[1,0,1,0,1]", 3) expects 3,                  // the only break sits exactly at the array seam
            args("[1,1,1,1]", 3) expects 0,                    // all equal, n > 3: run never reaches k
            args(
                "[0,1,0,1]",
                4
            ) expects 4,                    // k = n, even alternating: run grows past n, count caps at n
            args("[0,1,1,0,1,0,1]", 7) expects 1,              // k = n with one break: only the window that skips it
            args("[0,1,1,0,1,0,1]", 6) expects 2,              // k = n - 1 with one break: last loop iteration counts
            args("[1,0,1,0,1,0,1,0,1,0,1,0,1,0,1,0,1,0,1,0]", 7) expects 20, // longer fully alternating circle
        )

        @Test
        fun test() = check(
            ::numberOfAlternatingGroups,
            ::referenceSolution,
        )

        /**
         * ## Analysis (lt-check) — verified: 3 official + 14 added cases
         *
         * **Time:** O(n + k) = O(n) (since `k <= n`). The loop runs `1..n+k-2`, so at most `2n - 2` iterations,
         * each doing two `readCirc` calls (one `%` each) and one comparison. Best = average = worst: no early exit.
         *
         * **Space:** O(1) auxiliary — `run`, `count`, `maxOverlap`; `readCirc` is a local function capturing
         * `colors`, no array copy, no recursion.
         *
         * Optimal: O(n) time / O(1) space — reached. Every tile must be read at least once (flipping any single tile
         * can change the answer), so nothing beats Ω(n).
         *
         * **Correctness.**
         * - Invariant: after step `i`, `run` = length of the longest alternating stretch ending at unrolled position
         *   `i`. A window of `k` tiles ending at `i` is valid iff `run >= k`, so each valid window is counted exactly
         *   once — at its right end.
         * - The bound `maxOverlap = n + k - 2` is the crux: right ends run from `k - 1` to `n + k - 2`, exactly `n`
         *   positions = one per distinct start. Your comment ("do -1 to not count the beginning twice") is exactly
         *   right; one more iteration would recount the window starting at 0 on a fully alternating circle
         *   (`[0,1,0,1]`, k=4 → 4, not 5).
         * - Positions `< k - 1` can never reach `run >= k`, so starting the count from `i = 1` is safe.
         * - `run` can exceed `n` on a fully alternating even circle (up to `n + k - 1 <= 2·10^5`) — no Int overflow,
         *   and the walk length still caps `count` at `n`.
         * - Odd circles: `[0,1,0,1,0]`, k=5 → 1 — the seam pair (4,0) is equal, so the run resets once the walk
         *   crosses it.
         *
         * **Pattern.** Fixed-size sliding window on a circular array via *unrolling* (`i % n`), with the window's
         * validity maintained incrementally as a "streak ending here" counter — the same state shape as
         * longest-increasing-run or Kadane. Transfers to any "count windows whose adjacent pairs all satisfy P".
         *
         * **Alternatives.**
         * - *Concatenate* `colors + colors.copyOf(k - 1)` and scan linearly: same O(n) time, O(k) extra space, but
         *   no modulo — simpler to reason about.
         * - *Break-point counting*: mark the positions `j` where `colors[j] == colors[j+1 mod n]`; split the circle
         *   into maximal alternating arcs of length `L` and add `max(0, L - k + 1)` per arc (special-case "no breaks"
         *   → `n`). O(n), O(1), but the wrap-around arc and the no-break case are easy to get wrong — the streak scan
         *   avoids both.
         * - *Brute force*: check each of the `n` windows in O(k) → O(n·k), up to 10^10 at the limits — too slow.
         * - Micro: `%` costs a division per read; keeping `prev` and an index that wraps with `if (j == n) j = 0`
         *   avoids it. Irrelevant at n = 10^5, but it's the idiom in hot loops.
         *
         * **Parallelism.** The scan is a sequential dependency (`run[i]` needs `run[i-1]`), but it is a classic
         * *parallel prefix* shape: split the circle into P chunks, compute per chunk (prefix streak, suffix streak,
         * internal count, all-alternating flag), then stitch neighbours — windows straddling a seam are counted from
         * the left chunk's suffix + right chunk's prefix. Work O(n), span O(n/P + P). At 10^5 bytes the whole input
         * fits in L2 and the scan takes tens of microseconds; thread start-up alone dominates, so single-threaded is
         * the right call. Only for GB-scale streams would the chunked version pay off.
         *
         * **Real-world.** "Count windows where a local condition holds over k consecutive samples" is everywhere:
         * debouncing / signal-integrity checks (k alternating bits in a Manchester or clock signal), anomaly detection
         * ("k consecutive readings above threshold"), ring buffers in telemetry where the circular wrap is literal.
         * In production the input is a stream: the streak counter works online with O(1) state, which is exactly why
         * this formulation beats the arc-splitting one there.
         */
        fun numberOfAlternatingGroups(colors: IntArray, k: Int): Int {
            fun readCirc(idx: Int) = colors[idx % colors.size]
            val maxOverlap = colors.lastIndex + k - 1 // to not count k at the beginning twice do -1

            var run = 1
            var count = 0
            for (i in 1..maxOverlap) {
                run = if (readCirc(i) != readCirc(i - 1)) run + 1 else 1
                if (run >= k) count++
            }
            return count
        }

        /**
         * ## Reference (lt-ref) — sliding window over a circular array (run-length counting)
         *
         * **Restatement.** Tiles sit on a circle, each red (0) or blue (1). Count the starting positions `s` (there are
         * exactly `n` of them) such that the `k` consecutive tiles `s, s+1, …, s+k-1` (indices mod `n`) alternate in
         * colour — i.e. every pair of neighbours inside that window differs.
         *
         * **Pattern.** Fixed-size sliding window on a circular array, implemented by *unrolling* the circle (walk past
         * the end with `i % n`) and tracking the length of the current "good" run instead of re-checking each window.
         * It fits because the window's validity condition is local (adjacent pairs differ), so it can be maintained
         * incrementally in O(1) per step.
         *
         * ### Intuition
         * A window of `k` tiles is alternating iff the `k - 1` adjacent pairs inside it all differ. So keep `run` = the
         * length of the longest alternating stretch that *ends at the current tile*. A window ending at tile `i` is
         * valid exactly when `run >= k`. Every valid window is counted once — at its last tile. To cover windows that
         * wrap around the end of the array, just keep walking `k - 1` tiles past the end, reading `colors[i % n]`.
         *
         * ### Core concepts
         * - **Circular unrolling** — iterate over `0 until n + k - 1` and index with `i % n`; a circular problem becomes
         *   a linear one without copying the array (`colors + colors` would also work, at O(n) extra space).
         * - **Run length ending here** — `run[i] = run[i-1] + 1` if tile `i` differs from tile `i-1`, else `1`. The
         *   same "longest streak ending at i" state as in Kadane-style scans; it turns an O(k) window check into O(1).
         * - **Count each window at its right end** — windows end at positions `k-1 … n+k-2` of the unrolled walk:
         *   exactly `n` positions, one per distinct start, so nothing is double-counted even when `k == n`.
         * - **Run reset** — two equal neighbours break every window that contains both, so the run restarts at 1.
         *
         * ### Approach
         * 1. `run = 1` (the single tile at index 0 is trivially alternating), `count = 0`.
         * 2. For `i` in `1 until n + k - 1`: if `colors[i % n] != colors[(i - 1) % n]` then `run++`, else `run = 1`.
         * 3. If `run >= k`, the window of the last `k` tiles ending at `i` is alternating: `count++`.
         * 4. Return `count`.
         *
         * ### Complexity
         * O(n) time / O(1) space
         * - Time: `n + k - 2 <= 2n` iterations, O(1) each.
         * - Space: two counters; no copy of the array.
         *
         * ### Common pitfalls
         * - **Forgetting the wrap-around** — windows starting near the end continue at index 0 (`[0,0,1]`, k=3 → 1).
         * - **Over-walking** — iterating `0 until 2n` would count some windows twice; the walk must end at
         *   `n + k - 2` so that exactly `n` window ends are seen.
         * - **Fully alternating circle** — when the whole circle alternates (even `n`), the run never resets and
         *   grows past `n`; that's fine here because the walk length caps the count at `n`.
         * - **Odd circle** — `[0,1,0]` alternates as a line but tiles `2` and `0` are equal, so the circle has a break.
         */
        fun referenceSolution(colors: IntArray, k: Int): Int {
            val n = colors.size
            var run = 1
            var count = 0
            for (i in 1 until n + k - 1) {
                run = if (colors[i % n] != colors[(i - 1) % n]) run + 1 else 1
                if (run >= k) count++
            }
            return count
        }

    }
}
