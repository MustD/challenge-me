package leetcode.intervals

import leetcode.ProblemTest
import leetcode.args
import leetcode.expects
import leetcode.testCases
import org.junit.jupiter.api.Nested
import kotlin.test.Test

/**
 * 3169. Count Days Without Meetings  (https://leetcode.com/problems/count-days-without-meetings/)
 *
 * You are given a positive integer `days` representing the total number of days an employee is available for work
 * (starting from day 1). You are also given a 2D array `meetings` of size `n` where, `meetings[i] = [start_i, end_i]`
 * represents the starting and ending days of meeting `i` (inclusive).
 *
 * Return the count of days when the employee is available for work but no meetings are scheduled.
 *
 * Note: The meetings may overlap.
 *
 * Constraints:
 * - 1 <= days <= 10^9
 * - 1 <= meetings.length <= 10^5
 * - meetings[i].length == 2
 * - 1 <= meetings[i][0] <= meetings[i][1] <= days
 */
typealias I3169 = (Int, Array<IntArray>) -> Int

class I3169countDays {

    @Nested
    inner class Solution : ProblemTest<I3169> {

        override val cases = testCases<I3169>(
            args(10, "[[5,7],[1,3],[9,10]]") expects 2,
            args(5, "[[2,4],[1,3]]") expects 1,
            args(6, "[[1,6]]") expects 0,
            args(1, "[[1,1]]") expects 0,                          // minimum: single day, fully booked
            args(10, "[[4,6]]") expects 7,                         // free days at both the start and the end
            args(5, "[[1,2],[3,4]]") expects 1,                    // adjacent (touching) meetings, no overlap
            args(6, "[[1,3],[3,5]]") expects 1,                    // overlap on a single shared day
            args(4, "[[2,3],[2,3]]") expects 2,                    // duplicate meetings
            args(15, "[[5,12],[2,3],[1,10]]") expects 3,           // unsorted; nested + extending merge needs maxOf
            args(20, "[[1,10],[2,3],[4,5]]") expects 10,           // later meetings nested inside an earlier one
            args(1000000000, "[[2,999999]]") expects 999000002,    // days at max constraint
        )

        @Test
        fun test() = check(::countDays)

        /**
         * ## Analysis (lt-check) — verified: 3 official + 8 added cases
         *
         * **Pattern:** *merge intervals* — sort by start, sweep once, and either extend the last merged interval or
         * start a new one. Count what the union covers and subtract it from the total ("complement counting").
         *
         * **Time:** sort `O(n log n)` + merge sweep `O(n)` — **plus a hidden `O(covered days)` term**:
         * `merged.sumOf { it.count() }` calls `Iterable<Int>.count()`. `IntRange` is an `Iterable`, *not* a
         * `Collection`, so `count()` has no `size` shortcut and walks every element. Total is
         * `O(n log n + D)` with `D` = days covered by meetings, up to `10^9`. A single meeting `[1, 10^9]` costs
         * about a billion iterations (seconds), versus microseconds for the sort. The fix is arithmetic:
         * `it.last - it.first + 1`. That's why the large case in `cases` uses a 10^6-day meeting, not 10^9.
         *
         * **Space:** `sortedBy` copies into a new list, `O(n)`, and `merged` holds up to `n` ranges, `O(n)`. Sorting
         * `meetings` in place and summing during the sweep (keep only `curStart`/`curEnd`) gets auxiliary space down
         * to `O(1)` plus whatever the sort itself uses.
         *
         * **Optimal:** O(n log n) time / O(1) auxiliary space (in-place sort). Not reached as written: the `count()`
         * adds `O(D)` time and the copy + `merged` list add `O(n)` space. The algorithm itself is the optimal one.
         *
         * **Correctness notes:**
         * - The `0..0` sentinel works because every `start >= 1`, so the first meeting never "overlaps" it.
         * - `prevE >= s` merges overlaps, including a single shared day (`[1,3],[3,5]`). Touching intervals
         *   (`[1,2],[3,4]`) stay separate, which is fine here since you sum lengths and don't count gaps.
         * - `maxOf(e, prevE)` handles meetings nested inside an earlier, longer one (`[1,10],[2,3]`). Without it the
         *   merged end would shrink.
         * - `Int` is safe for the sum: merged intervals are disjoint and lie within `[1, days]`, so the total is
         *   `<= days <= 10^9 < Int.MAX_VALUE`. Summing the *raw*, unmerged lengths could overflow `Int`
         *   (10^5 × 10^9).
         * - Minor: `e` in `sortedBy { (s, e) -> s }` is unused. `sortedBy { it[0] }` is cleaner.
         *
         * **Alternatives:**
         * - *Count gaps directly:* sort, keep `maxEnd` seen so far, and add `max(0, s - maxEnd - 1)` for each meeting
         *   plus `days - maxEnd` at the end. Same `O(n log n)`, `O(1)` extra, no list of merged ranges. It's the same
         *   merge idea, viewed from the free side.
         * - *Difference array / sweep line:* `+1` at `start`, `-1` at `end+1`, prefix-sum, count zeros. `O(days)`
         *   memory, which is impossible for `days = 10^9`. Compressing coordinates (a sorted `TreeMap` of event points)
         *   brings it back to `O(n log n)`. That's more machinery for the same bound, but it generalises to "days with
         *   at least k meetings".
         * - Nothing beats `O(n log n)` in the comparison model, because computing the union of intervals needs
         *   their order. Counting sort only helps when the coordinate range is small, and here it's 10^9.
         *
         * **Parallelism:** n = 10^5 sorts in single-digit milliseconds, so threads cost more than they save. In
         * principle the merge can be parallelised: sort chunks in parallel (`parallelSort`), merge each chunk's
         * intervals, then stitch the boundaries between chunks. Interval union is associative, so it fits a
         * parallel reduce. The speedup is capped by the sort, which in practice is memory-bound.
         *
         * **Real world:** calendar free/busy queries (merge everyone's busy blocks, then read the gaps), coalescing
         * byte ranges in HTTP range requests or file-system extents, merging IP/CIDR blocks, and computing SLA
         * downtime from overlapping incident windows. In production the intervals often arrive already sorted, or in
         * an interval tree, and the "count days" step must stay arithmetic, never iterate. Your `count()` is exactly
         * the bug that turns a 1-ms query into a multi-second one when someone books a year-long range.
         */
        fun countDays(days: Int, meetings: Array<IntArray>): Int {
            val sorted = meetings.sortedBy { (s, e) -> s }

            val merged = mutableListOf<Pair<Int, Int>>()
            sorted.forEach { (s, e) ->
                val (prevS, prevE) = (merged.lastOrNull() ?: (0 to 0))
                if (prevE >= s) { //range overlap
                    merged.removeLastOrNull()
                    merged.addLast(prevS to maxOf(e, prevE))
                } else {
                    merged.addLast(s to e)
                }
            }

            val meetingDays = merged.sumOf { (s, e) -> e - s + 1 }

            return days - meetingDays
        }

    }
}
