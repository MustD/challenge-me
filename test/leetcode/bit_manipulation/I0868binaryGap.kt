package leetcode.bit_manipulation

import leetcode.ProblemTest
import leetcode.expects
import leetcode.testCases
import org.junit.jupiter.api.Nested
import kotlin.test.Test

/**
 * 868. Binary Gap  (https://leetcode.com/problems/binary-gap/)
 *
 * Given a positive integer `n`, find and return the longest distance between any two adjacent `1`'s in the binary
 * representation of `n`. If there are no two adjacent `1`'s, return `0`.
 *
 * Two `1`'s are adjacent if there are only `0`'s separating them (possibly no `0`'s). The distance between two `1`'s
 * is the absolute difference between their bit positions. For example, the two `1`'s in `"1001"` have a distance of 3.
 *
 * Constraints:
 * - 1 <= n <= 10^9
 */
typealias I0868 = (Int) -> Int

class I0868binaryGap {

    @Nested
    inner class Solution : ProblemTest<I0868> {

        override val cases = testCases<I0868>(
            22 expects 2,
            8 expects 0,
            5 expects 2,
            1 expects 0,                // minimum n, single 1-bit
            3 expects 1,                // adjacent 1s with no zeros between
            6 expects 1,                // trailing zero must not count as a gap
            536870912 expects 0,        // 2^29: single bit at the highest reachable position
            536870913 expects 29,       // 2^29 + 1: widest possible gap, spans MSB to bit 0
            261 expects 6,              // 100000101: widest gap is the first (high-order) one
            321 expects 6,              // 101000001: widest gap is the last (low-order) one
            1000000000 expects 3,       // maximum n
        )

        @Test
        fun test() = check(
            ::binaryGap,
            ::referenceSolution,
        )

        /**
         * ## Analysis (lt-check) — verified: 3 official + 8 added cases
         *
         * **Time:** O(B), where B = 31 is the number of bits you examine. Two passes: 31 iterations to fill `arr`
         * (MSB first, `arr[0]` = bit 30), then one walk from the first set bit to the end of the array. Since B is
         * fixed it is O(1) in n, but more exactly it is O(log n), because only the bits from the highest set bit down
         * do real work.
         *
         * **Space:** O(B). The 32-slot `BooleanArray` is the only auxiliary storage, and it is fixed size, so O(1) in n.
         * Nothing is recursive.
         *
         * **Optimal:** O(log n) time / O(1) space. Yours reaches both bounds. The array is not needed, though (see below).
         *
         * **Correctness.** `curr` counts the steps since the last 1 seen. When a 1 arrives, `curr` is exactly the
         * distance to the previous 1, so you record it and then reset. Because the walk starts *at* the first 1,
         * that first 1 records `max(0, 0)`, which is harmless, and leading zeros never count as a gap. Trailing zeros
         * after the last 1 increase `curr`, but no later 1 ever records them. That is why `6` (`110`) returns 1 and
         * `8` returns 0. Details your code relies on:
         * - `indexOfFirst` returns -1 for `n = 0`, and the range `-1..31` would then throw. The constraint
         *   `n >= 1` rules that out.
         * - `arr[31]` is never written, so it always stays `false`, and bit 31 (the sign bit) is never read. That is
         *   fine for `n <= 10^9 < 2^30`. A negative `Int` would be handled wrongly, but it cannot occur.
         * - `n and shiftB == shiftB` parses as `(n and shiftB) == shiftB`, because infix `and` binds tighter than `==`
         *   in Kotlin. This is correct, but it is a classic place to add parentheses for the reader.
         *
         * **Pattern:** bit scanning with a "distance since the last event" counter. It is the same single-pass idea
         * as "max gap between occurrences" in an array, run over the bit sequence. Copying the bits into a
         * `BooleanArray` first turns a bit problem into the familiar array problem, which is a fine way to get
         * unstuck, but it is an extra materialization step.
         *
         * **Alternatives.**
         * - *Single pass straight from the bits, LSB first, no array:* `var last = -1; for (i in 0..30) if (n shr i and 1
         *   == 1) { if (last >= 0) best = maxOf(best, i - last); last = i }`. Same O(log n), O(1) truly constant
         *   space, and one loop instead of two. Remembering the last *index* rather than counting steps is usually
         *   the less error-prone form, because you never have to argue about where the `curr++` goes.
         * - *Lowest-set-bit jumps:* use `Integer.numberOfTrailingZeros(n)`, then `n and (n - 1)` to clear that bit,
         *   and repeat. This costs O(popcount) iterations instead of O(bit length), and each step is one CPU
         *   instruction (`tzcnt`). It pays off for sparse bit patterns.
         * - *String route:* `Integer.toBinaryString(n)`, then scan for `'1'` indices. It reads well but allocates a
         *   string. It is fine for a quick answer and wasteful in a hot loop.
         *
         * **Parallelism:** none worth having. The input is at most 31 bits, which a single core scans in a few
         * nanoseconds, while a thread handoff costs microseconds. Even in theory, the gap that straddles a chunk
         * boundary needs a merge step (each chunk reports its first 1, last 1 and best inner gap). That is the
         * standard "segment summary" trick for parallel scans, and it only pays on very long bitsets (millions of
         * bits), not on a single `Int`.
         *
         * **Real world.** Gap and run-length scans over bitsets show up in allocators (finding the largest free run
         * in a page or block bitmap), in compressed bitmap indexes (Roaring and EWAH encode runs of zeros between
         * set bits), and in network or telemetry analysis (longest silence between heartbeats in a bit-packed
         * timeline). There the bitset is a `LongArray` of words, and the production version uses
         * `numberOfTrailingZeros` / `numberOfLeadingZeros` per word instead of testing bit by bit.
         */
        fun binaryGap(n: Int): Int {
            var best = 0
            var curr = 0

            val arr = BooleanArray(32)
            (0..30).forEach { bc ->
                val shiftB = 1.shl(30 - bc)
                arr[bc] = n and shiftB == shiftB
            }

            val first1 = arr.indexOfFirst { it }
            (first1..arr.lastIndex).forEach {
                if (arr[it]) {
                    best = maxOf(curr, best)
                    curr = 0
                }
                curr++
            }
            return best
        }

        /**
         * ## Reference (lt-ref) — bit scanning with a "last seen position" tracker
         *
         * **Restatement.** Write `n` in binary and number the bits from the right (bit 0 = least significant). Look at
         * the positions of all the `1` bits. Among consecutive pairs of them, return the largest difference in
         * position. With fewer than two `1`s there is no pair, so the answer is 0.
         *
         * **Pattern.** This is "maximum gap between consecutive occurrences" (the same scan you would run over an
         * array to find the widest gap between equal elements), applied to the bit sequence of an integer. It fits
         * because only the *positions* of the 1s matter, and consecutive positions can be visited in one ordered
         * pass while remembering just the previous one.
         *
         * ### Intuition
         * You never need to store every 1-position: the gap that ends at a given 1 depends only on the 1 just before
         * it. So walk the set bits in order, remember the index of the last one, and when a new one appears,
         * `index - last` is a candidate answer. Zeros never have to be looked at individually: jump straight from one
         * set bit to the next with "count trailing zeros" + "clear lowest set bit".
         *
         * ### Core concepts
         * - *Previous-occurrence tracking* — keep the position of the last event instead of counting steps since it.
         *   The distance is then a subtraction, with no off-by-one arguments about where to increment a counter.
         * - *Sentinel "not seen yet"* — `last = -1` marks that no 1 has appeared, so the first 1 opens a gap rather
         *   than closing one. That is exactly how leading/trailing zeros are kept out of the answer.
         * - *`x.countTrailingZeroBits()`* (Java: `Integer.numberOfTrailingZeros`) — the index of the lowest set bit of `x` (a single `tzcnt`/`ctz` instruction).
         *   It turns "scan bit by bit" into "jump to the next 1".
         * - *`x and (x - 1)`* — clears the lowest set bit of `x`. Subtracting 1 flips the lowest 1 and every 0 below
         *   it; AND-ing with the original wipes them. Looping until `x == 0` visits each set bit exactly once.
         *
         * ### Approach
         * 1. `best = 0`, `last = -1`, `x = n`.
         * 2. While `x != 0`:
         *    - `pos = x.countTrailingZeroBits()` — the next 1, going from low to high bits.
         *    - If `last >= 0`, update `best = max(best, pos - last)`.
         *    - `last = pos`; `x = x and (x - 1)` to drop that bit.
         * 3. Return `best`.
         *
         * ### Complexity
         * O(log n) time / O(1) space.
         * - Time: one iteration per set bit, at most popcount(n) <= 30 for `n <= 10^9`, and each step is O(1).
         *   A plain bit-by-bit scan would be O(bit length) = O(log n) too; this is never worse.
         * - Space: three `Int` variables, no array or string.
         *
         * ### Common pitfalls
         * - Counting zeros *before the first 1* or *after the last 1* as a gap (e.g. `8` = `1000` must give 0, and
         *   `6` = `110` must give 1, not 2). Only gaps closed by a 1 on both sides count.
         * - Distance is the difference of positions, not the number of zeros between them: `"1001"` has 2 zeros but
         *   distance 3, and `"11"` has distance 1.
         * - Operator precedence in Kotlin: `x and 1 == 1` parses as `(x and 1) == 1` only because infix functions
         *   bind tighter than `==`; parenthesize when in doubt. Also `x and x - 1` is `x and (x - 1)` for the same
         *   reason — the arithmetic binds first.
         * - Going through `Integer.toBinaryString(n)` works but allocates a string; and if `n` could be negative,
         *   loop bounds based on 31 bits would miss the sign bit (not an issue here: `n >= 1`).
         */
        fun referenceSolution(n: Int): Int {
            var best = 0
            var last = -1
            var x = n
            while (x != 0) {
                val pos = x.countTrailingZeroBits()
                if (last >= 0) best = maxOf(best, pos - last)
                last = pos
                x = x and (x - 1)
            }
            return best
        }

    }
}
