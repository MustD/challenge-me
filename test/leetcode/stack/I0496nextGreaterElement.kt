package leetcode.stack

import leetcode.ProblemTest
import leetcode.args
import leetcode.expects
import leetcode.testCases
import org.junit.jupiter.api.Nested
import kotlin.test.Test

/**
 * 496. Next Greater Element I  (https://leetcode.com/problems/next-greater-element-i/)
 *
 * The next greater element of some element x in an array is the first greater element that is to the right of x in the
 * same array.
 *
 * You are given two distinct 0-indexed integer arrays nums1 and nums2, where nums1 is a subset of nums2.
 *
 * For each 0 <= i < nums1.length, find the index j such that nums1[i] == nums2[j] and determine the next greater
 * element of nums2[j] in nums2. If there is no next greater element, then the answer for this query is -1.
 *
 * Return an array ans of length nums1.length such that ans[i] is the next greater element as described above.
 *
 * Example 1:
 * Input: nums1 = [4,1,2], nums2 = [1,3,4,2]
 * Output: [-1,3,-1]
 *
 * Example 2:
 * Input: nums1 = [2,4], nums2 = [1,2,3,4]
 * Output: [3,-1]
 *
 * Constraints:
 * - 1 <= nums1.length <= nums2.length <= 1000
 * - 0 <= nums1[i], nums2[i] <= 10^4
 * - All integers in nums1 and nums2 are unique.
 * - All the integers of nums1 also appear in nums2.
 *
 * Follow up: Could you find an O(nums1.length + nums2.length) solution?
 */
typealias I0496 = (IntArray, IntArray) -> IntArray

class I0496nextGreaterElement {

    @Nested
    inner class Solution : ProblemTest<I0496> {

        override val cases = testCases<I0496>(
            args("[4,1,2]", "[1,3,4,2]") expects "[-1,3,-1]",
            args("[2,4]", "[1,2,3,4]") expects "[3,-1]",
            args("[5]", "[5]") expects "[-1]",                                  // single element, minimum size
            args(
                "[4,3,2,1]",
                "[4,3,2,1]"
            ) expects "[-1,-1,-1,-1]",             // strictly decreasing: nothing ever popped
            args("[3,1,2]", "[1,2,3,4]") expects "[4,2,3]",                     // nums1 order differs from nums2 order
            args("[0,10000]", "[0,5,10000]") expects "[5,-1]",                  // value bounds 0 and 10^4
            args(
                "[6,5,4,3,7]",
                "[6,5,4,3,7,1]"
            ) expects "[7,7,7,7,-1]",        // one element pops a long run off the stack
            args("[1,2,3,5,4]", "[2,1,3,5,4]") expects "[3,3,5,-1,-1]",         // first greater, not the maximum
            args(
                "[1,5]",
                "[5,1,2,6]"
            ) expects "[2,6]",                         // valley: inner answer resolves before outer
        )

        @Test
        fun test() = check(
            ::nextGreaterElement,
            ::referenceSolution,
        )

        /**
         * ## Analysis (lt-check) — verified: 2 official + 7 added cases
         *
         * **Time: O(n + m)** (n = nums1.size, m = nums2.size). The `while` loop looks nested, but every element of
         * nums2 is pushed exactly once and popped at most once, so the total pop work across the whole `forEach` is
         * O(m) — amortized O(1) per element. The final `map` is n expected-O(1) hash lookups.
         *
         * **Space: O(m)** auxiliary — the stack holds up to m values (strictly decreasing input never pops), and the
         * map holds one entry per element that found a greater value (at most m − 1). The output array is O(n).
         * Elements left on the stack at the end are exactly those with no greater element; they are never inserted
         * and fall through to `getOrDefault(-1)` — a neat way to avoid a second "drain" loop.
         *
         * Optimal: O(n + m) time / O(m) space — reached; this is the follow-up's target. Every element of nums2 must be
         * read at least once, so nothing asymptotically faster exists.
         *
         * **Correctness.** Invariant: the stack is strictly decreasing from bottom to top and contains exactly the
         * elements seen so far whose next greater element is not yet known. When `n` arrives, every stacked value
         * `< n` has `n` as its *first* greater element to the right — any earlier element between them would have
         * popped it already. Because values are unique, `<` vs `<=` never matters here (with duplicates you would have
         * to decide whether "greater" is strict — `<` is the right choice for strict). Keying the map by *value* is
         * only valid because the constraints guarantee uniqueness; with duplicates you'd key by index.
         *
         * **Pattern: monotonic stack** ("next greater/smaller element"). Decreasing stack → next greater; increasing
         * stack → next smaller; iterate right-to-left to get "previous" variants. Same template drives 503 (circular —
         * iterate 2m with `i % m`), 739 Daily Temperatures (store indices, answer = distance), 84 Largest Rectangle in
         * Histogram, 42 Trapping Rain Water, 901 Online Stock Span.
         *
         * **Alternatives.**
         * - Brute force: for each nums1 value, find it in nums2 and scan right — O(n·m) time, O(1) space. Fine at
         *   m ≤ 1000 (10^6 ops), but it's what the follow-up asks you to beat.
         * - Value-indexed array instead of a `MutableMap` (values ≤ 10^4): `IntArray(10_001) { -1 }` gives the same
         *   O(n + m) with no boxing/hashing; `mutableMapOf` is a `LinkedHashMap<Int, Int>` that boxes every key and
         *   value above 127. Constant-factor only, and it trades O(m) for O(max value) space.
         * - An `IntArray`-backed stack with a top pointer avoids `ArrayDeque<Int>` boxing for the same reason.
         *
         * **Parallelism.** Not worth it: m ≤ 1000 runs in microseconds, and the scan is inherently sequential (each
         * element's answer depends on everything to its right). It *can* be parallelized — split nums2 into chunks,
         * run the stack per chunk, then resolve each chunk's leftover (unresolved) stack against the chunks to its
         * right, or use a parallel "all nearest larger values" algorithm (O(log m) depth, O(m) work on a PRAM) — but
         * the merge step and thread overhead dwarf the gain at anything below millions of elements.
         *
         * **Real world.** Monotonic stacks/deques show up in stock-span and "time until next higher price" analytics,
         * sliding-window max/min in stream processing (monotonic deque — 239), skyline/histogram rectangle problems in
         * layout and image processing, and the bracket/visibility style "who sees whom" queries. In production the
         * data is often a stream, so the single forward pass with bounded pending state is the real selling point.
         */
        fun nextGreaterElement(nums1: IntArray, nums2: IntArray): IntArray {
            val index = mutableMapOf<Int, Int>()
            val stack = ArrayDeque<Int>()
            nums2.forEach { n ->
                while (stack.isNotEmpty() && stack.last() < n) {
                    index[stack.removeLast()] = n
                }
                stack.addLast(n)
            }

            return nums1.map { index.getOrDefault(it, -1) }.toIntArray()
        }

        /**
         * ## Reference (lt-ref) — monotonic stack (next greater element)
         *
         * **Restatement.** For every value in `nums2`, find the first value to its right that is strictly larger (or -1
         * if there is none). Then answer the queries in `nums1` — each one is a value that appears in `nums2` — by
         * looking up that precomputed answer.
         *
         * **Pattern: monotonic stack.** "For each element, find the nearest element to the right/left that is
         * greater/smaller" is the textbook signal for a monotonic stack. The brute force rescans to the right for every
         * element (O(m²)); the stack removes the rescanning by keeping only the elements whose answer is still unknown,
         * in an order that lets one new element resolve many of them at once.
         *
         * ### Intuition
         * Scan `nums2` left to right and keep a stack of values still "waiting" for a greater value. If a waiting value
         * were smaller than a value above it on the stack, that later value would already have been its answer — so the
         * waiting values are always strictly decreasing from bottom to top. When a new value `x` arrives, every waiting
         * value smaller than `x` sits at the top of the stack: pop them all, and `x` is their answer, because nothing
         * between them and `x` was larger (otherwise they'd already be gone). Then `x` itself starts waiting.
         *
         * The queries are a separate concern: because all values are unique, the answer can be stored *by value* and
         * `nums1` becomes plain lookups.
         *
         * ### Core concepts
         * - **Monotonic stack invariant** — the stack stays sorted (here strictly decreasing). Enforcing it on push is
         *   exactly the moment answers are discovered; decreasing ↔ "next greater", increasing ↔ "next smaller".
         * - **Amortized analysis** — the inner `while` looks quadratic, but each element is pushed once and popped at
         *   most once, so all pops together cost O(m). Count operations per element, not per loop iteration.
         * - **Precompute, then answer queries** — solve the problem for the whole of `nums2` once, store the results in
         *   a lookup table, and each query becomes O(1) instead of its own scan.
         * - **Value-indexed table** — with values bounded (0..10⁴) and unique, an `IntArray` indexed by value is a
         *   hash map without hashing or boxing; elements never popped keep the default -1.
         *
         * ### Approach
         * 1. `next = IntArray(10_001) { -1 }` — the answer for each value, -1 meaning "no greater element".
         * 2. `stack = IntArray(nums2.size)` with a `top` pointer (an array-backed stack, no boxing).
         * 3. For each `x` in `nums2`: while the stack is non-empty and its top is `< x`, pop it and set
         *    `next[popped] = x`. Then push `x`.
         * 4. Whatever remains on the stack has no greater element — it already holds -1, so no drain loop is needed.
         * 5. Return `IntArray(nums1.size) { next[nums1[it]] }`.
         *
         * ### Complexity
         * O(n + m) time / O(m) space (n = nums1.size, m = nums2.size; the value table is a fixed 10⁴ + 1 ints).
         * - Time: each of the m elements is pushed and popped at most once, plus n O(1) lookups.
         * - Space: the stack holds at most m values (strictly decreasing input never pops); the value table is
         *   constant-size for these constraints (use a hash map instead if values were unbounded).
         *
         * ### Common pitfalls
         * - Thinking the `while` makes it O(m²) and reaching for the brute force — it is amortized O(m).
         * - Wrong monotonic direction: popping on `>` yields next *smaller*, not next greater.
         * - Answering "the maximum to the right" instead of "the *first* greater to the right" (`[2,1,3,5]`: the answer
         *   for 1 is 3, not 5).
         * - Indexing the answer by position in `nums1` while scanning `nums2` — the two arrays have different orders;
         *   key by value (valid only because values are unique; with duplicates, key by index).
         * - Forgetting the elements left on the stack at the end — they must map to -1.
         * - `<` vs `<=` doesn't matter here (unique values), but in duplicate-allowed variants `<` keeps "greater"
         *   strict.
         */
        fun referenceSolution(nums1: IntArray, nums2: IntArray): IntArray {
            val next = IntArray(10_001) { -1 }
            val stack = IntArray(nums2.size)
            var top = 0
            for (x in nums2) {
                while (top > 0 && stack[top - 1] < x) {
                    next[stack[--top]] = x
                }
                stack[top++] = x
            }
            return IntArray(nums1.size) { next[nums1[it]] }
        }

    }
}
