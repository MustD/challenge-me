package leetcode.sliding_window

import leetcode.ProblemTest
import leetcode.expects
import leetcode.testCases
import org.junit.jupiter.api.Nested
import kotlin.test.Test

/**
 * 3090. Maximum Length Substring With Two Occurrences  (https://leetcode.com/problems/maximum-length-substring-with-two-occurrences/)
 *
 * Given a string s, return the maximum length of a substring such that it contains at most two occurrences of each
 * character.
 *
 * Constraints:
 * - 2 <= s.length <= 100
 * - s consists only of lowercase English letters.
 */
typealias I3090 = (String) -> Int

class I3090maximumLengthSubstring {

    @Nested
    inner class Solution : ProblemTest<I3090> {

        override val cases = testCases<I3090>(
            "bcbbbcba" expects 4,
            "aaaa" expects 2,
            "ab" expects 2,                                                     // min length, all distinct
            "aa" expects 2,                                                     // min length, one char twice
            "abcdefghijklmnopqrstuvwxyzabcdefghijklmnopqrstuvwxyz" expects 52,  // whole string valid, never shrinks
            "abcdefghijklmnopqrstuvwxyzabcdefghijklmnopqrstuvwxyza" expects 52, // third occurrence only at the very end
            "abcabcabc" expects 6,                                              // periodic, window slides by one
            "aaabcbc" expects 6,                                                // answer is a suffix
            "abbacccc" expects 6,                                               // answer is a prefix
            "abacabad" expects 5,                                               // shrink must pass over other chars
        )

        @Test
        fun test() = check(
            ::maximumLengthSubstring,
            ::referenceSolution,
        )

        /**
         * ## Analysis (lt-check) — verified: 2 official + 8 added cases
         *
         * **Pattern:** variable-size sliding window ("longest window satisfying a per-element frequency limit") —
         * grow `hi` every step, shrink `lo` while the window is invalid, record the window length after each repair.
         * Same template as 3. Longest Substring Without Repeating Characters (limit 1) and 904. Fruit Into Baskets.
         *
         * **Time:** `lo` and `idx` each move forward at most `n` times, so the window work is amortized O(n). But
         * `check()` scans the *whole* map (up to σ = 26 entries, zero-count keys are never removed) and runs once per
         * step plus once per shrink, so the precise bound is O(n·σ). With σ fixed at 26 that is O(n), matching the
         * self-reported complexity — just with a 26x constant hidden in it.
         *
         * **Space:** O(σ) = O(1) — the map holds at most 26 boxed `Char → Int` entries. No recursion.
         *
         * Optimal: O(n) time / O(1) space — reached (alphabet-bounded). Every character has to be read, so nothing
         * beats O(n).
         *
         * **Correctness notes**
         * - Invariant: after the `while`, `s[lo..idx]` is the longest valid window ending at `idx` — the violation was
         *   caused by `ch` alone, and dropping characters from the left is the only way to fix it.
         * - Insight worth keeping: before adding `ch` the window was valid, so **only `ch` can be over the limit**.
         *   `while (index.getValue(ch) > 2)` is an exact replacement for `check()` and makes every step O(1), dropping
         *   the σ factor. A global "is the window still valid?" scan is the usual hidden cost in sliding-window code.
         * - `best = idx - lo` then `return best + 1` is an off-by-one shift that works only because `best` is always
         *   updated at least once; for an empty string it would return 1. The constraints (`length >= 2`) save it —
         *   `best = maxOf(best, idx - lo + 1)` and `return best` would not need them.
         *
         * **Alternatives**
         * - `IntArray(26)` indexed by `ch - 'a'` instead of `MutableMap<Char, Int>`: same O(1) space, no boxing or
         *   hashing — typically several times faster in practice.
         * - Brute force over all O(n²) substrings with an incremental count per start: O(n²), trivially fine for
         *   n ≤ 100, but doesn't scale and teaches nothing transferable.
         * - "Jump" variant: store the last two positions of each char and move `lo` straight past the older one —
         *   still O(n), avoids the shrink loop, but is harder to generalize to a limit `k`.
         *
         * **Parallelism:** not worth it — n ≤ 100. In general the window is inherently sequential; a divide-and-conquer
         * split would need to merge answers that cross the boundary (O(n) extra work per merge), so for strings the
         * only realistic speedup is running many independent strings in parallel.
         *
         * **Real world:** rate limiting / burst detection ("at most k events of a type within a window"), dedup in
         * streaming pipelines, and log analytics over sliding time windows — there the window is time-based and the
         * key space is unbounded, so the count map becomes a real hash map and `check()`-style global scans would be
         * O(keys) per event, which is why production code tracks only the key that just changed.
         */
        fun maximumLengthSubstring(s: String): Int {
            val index = mutableMapOf<Char, Int>()
            fun check() = index.all { [_, v] -> v <= 2 }

            // ababcacdd
            var best = 0
            var lo = 0
            s.forEachIndexed { idx, ch ->
                index.merge(ch, 1, Int::plus)
                while (check().not()) {
                    val loC = s[lo]
                    index[loC] = index.getValue(loC) - 1
                    lo++
                }
                best = maxOf(best, idx - lo)
            }
            return best + 1
        }

        /**
         * ## Reference (lt-ref) — variable-size sliding window with a frequency array
         *
         * **Restatement:** find the longest contiguous piece of `s` in which no letter appears more than twice.
         *
         * **Pattern:** variable-size sliding window ("longest window satisfying a constraint"). It fits because the
         * constraint is *monotone*: if a window is valid, every window inside it is valid too; if it is invalid, every
         * window containing it is invalid. So for each right end there is a single leftmost valid start, and that start
         * only ever moves right — two pointers that each move forward at most `n` times.
         *
         * ### Intuition
         * Extend the window one character at a time on the right. The window was valid before the new character `c`
         * arrived, so if it is invalid now, **`c` is the only letter that can be over the limit** — no need to re-check
         * the whole window. Drop characters from the left until `c`'s count is back to 2; what remains is the longest
         * valid window ending here. The answer is the maximum of those lengths.
         *
         * ### Core concepts
         * - **Monotone window predicate** — validity is preserved by shrinking and broken by growing; this is what
         *   allows the left pointer to never move backward, giving amortized O(n).
         * - **Grow-then-repair loop** — always grow `hi`; shrink `lo` *while* invalid; record the answer *after* the
         *   repair, when the window is guaranteed valid.
         * - **Local violation check** — only the element just added can break the invariant, so the repair condition
         *   tests one counter instead of scanning all counts.
         * - **Bounded-alphabet frequency array** — `IntArray(26)` indexed by `c - 'a'` is an O(1)-space, hash-free
         *   counter for lowercase letters.
         *
         * ### Approach
         * 1. `count = IntArray(26)`, `lo = 0`, `best = 0`.
         * 2. For each `hi` in `s.indices`: increment `count[s[hi] - 'a']`.
         * 3. While that count is > 2: decrement `count[s[lo] - 'a']` and advance `lo`.
         * 4. `best = max(best, hi - lo + 1)`.
         * 5. Return `best`.
         *
         * ### Complexity
         * O(n) time / O(1) space
         * - Time: `hi` and `lo` each advance at most `n` times; every step does O(1) work.
         * - Space: a fixed 26-slot counter, independent of `n`.
         *
         * ### Common pitfalls
         * - Shrinking with `if` instead of `while`: one step left is not always enough (in `"abacabad"`, a third `a`
         *   may require dropping several other letters first).
         * - Recording the length *before* the repair loop, when the window may still be invalid.
         * - Off-by-one in the length: a window `[lo, hi]` inclusive has length `hi - lo + 1`.
         * - Re-validating the entire window each step — correct, but adds a σ (alphabet-size) factor and does not scale
         *   to unbounded key spaces.
         * - Generalizing to "at most `k` occurrences": just replace `2` with `k`; the template is unchanged.
         */
        fun referenceSolution(s: String): Int {
            val count = IntArray(26)
            var lo = 0
            var best = 0
            for (hi in s.indices) {
                val c = s[hi] - 'a'
                count[c]++
                while (count[c] > 2) {
                    count[s[lo] - 'a']--
                    lo++
                }
                best = maxOf(best, hi - lo + 1)
            }
            return best
        }

    }
}
