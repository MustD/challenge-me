package leetcode.stack

import leetcode.ProblemTest
import leetcode.expects
import leetcode.testCases
import org.junit.jupiter.api.Nested
import kotlin.test.Test

/**
 * 1475. Final Prices With a Special Discount in a Shop  (https://leetcode.com/problems/final-prices-with-a-special-discount-in-a-shop/)
 *
 * You are given an integer array `prices` where `prices[i]` is the price of the `i`th item in a shop.
 *
 * There is a special discount for items in the shop. If you buy the `i`th item, then you will receive a discount
 * equivalent to `prices[j]` where `j` is the minimum index such that `j > i` and `prices[j] <= prices[i]`. Otherwise,
 * you will not receive any discount at all.
 *
 * Return an integer array `answer` where `answer[i]` is the final price you will pay for the `i`th item of the shop,
 * considering the special discount.
 *
 * Constraints:
 * - 1 <= prices.length <= 500
 * - 1 <= prices[i] <= 1000
 */
typealias I1475 = (IntArray) -> IntArray

class I1475finalPrices {

    @Nested
    inner class Solution : ProblemTest<I1475> {

        override val cases = testCases<I1475>(
            "[8,4,6,2,3]" expects "[4,2,4,2,3]",
            "[1,2,3,4,5]" expects "[1,2,3,4,5]",
            "[10,1,1,6]" expects "[9,0,1,6]",
            "[5]" expects "[5]",                        // single element, no discount
            "[5,4,3,2,1]" expects "[1,1,1,1,1]",        // strictly decreasing, every item discounted by its neighbor
            "[3,3,3]" expects "[0,0,3]",                // all equal: <= means ties discount
            "[4,7,4]" expects "[0,3,4]",                // equal value hidden behind a larger one
            "[9,5,1,4]" expects "[4,4,1,4]",            // first qualifying index, not the smallest later price
            "[2,5,4,1]" expects "[1,1,3,1]",            // stack must pop several entries to reach the answer
            "[1000,1]" expects "[999,1]",               // max and min values
        )

        @Test
        fun test() = check(
            ::finalPrices,
            ::referenceSolution,
        )

        /**
         * ## Analysis (lt-check) — verified: 3 official + 7 added cases
         *
         * **Pattern:** monotonic stack, "next smaller-or-equal element", scanned right to left. Every
         * "next greater / next smaller / previous ..." problem has this same shape (496, 503, 739, 84, 907).
         *
         * **Time: O(n).** The `downTo` loop runs n times. The inner `while` can look costly, but each price is
         * pushed exactly once and popped at most once, so all the pops together cost at most n (amortized O(1)
         * per index). The final `mapIndexed` + `toIntArray` adds another O(n) pass. Best, average and worst
         * cases are all Θ(n).
         *
         * **Space: O(n) auxiliary.** In the worst case (non-decreasing input such as `[1,2,3,4,5]`) the deque holds
         * all n values. `index` can also hold up to n entries (decreasing input), and each one is a boxed
         * `Int -> Int` `HashMap` entry, which costs much more memory than an `IntArray` slot. `mapIndexed` also
         * creates a temporary `List<Int>` before `toIntArray`, so the output is built twice.
         *
         * **Optimal: O(n) time / O(n) space.** Yours reaches it. You can't beat O(n) time, because every price has
         * to be read. Getting below O(n) extra space means the O(n²) brute force (O(1) extra space).
         *
         * **Why it's correct:**
         * - Invariant: before index `idx` is processed, the deque holds a non-decreasing chain of candidates from
         *   `idx+1..lastIndex`, with the nearest one on top.
         * - A candidate `v > price` can never be the answer for `idx`. It can't be the answer for any index further
         *   left either: `prices[idx]` sits closer to those indices and is `<= v`, so it would be found first. So
         *   popping `v` loses nothing.
         * - You pop only on strictly `>`, so an equal value stays on the stack. That is what the `<=` in the
         *   statement needs (`[3,3,3]` → `[0,0,3]`, `[4,7,4]` → `[0,3,4]`). Popping on `>=` would be the classic
         *   off-by-one here.
         * - Storing *values* instead of *indices* works only because the answer needs the discount value, not
         *   where it sits. A variant that asks for distances (e.g. 739 Daily Temperatures) would need indices.
         * - An empty deque means no discount. `getOrDefault(idx, 0)` turns that into "subtract 0".
         *
         * **Small simplification (same complexity):** the map isn't needed. Write the answer straight into a copy:
         * `val ans = prices.copyOf()`, then `if (queue.isNotEmpty()) ans[idx] -= queue.last()`. That removes the
         * boxing, the hash lookups and the extra list.
         *
         * **Alternatives:**
         * - Brute force: for each `i`, scan `j > i` until `prices[j] <= prices[i]`. O(n²) time / O(1) extra space.
         *   With n ≤ 500 that is at most ~125k comparisons, so it is perfectly fine here and simpler. The stack
         *   only pays off when n is large.
         * - Left-to-right index stack: keep the indices still waiting for a discount. When `prices[i] <=
         *   prices[stack.top]`, pop each such index `k` and set `ans[k] -= prices[i]`. Same O(n)/O(n) cost. It
         *   solves the problem from the "waiting items" side and can run in place on a copy of `prices`. This form
         *   also works on a stream, where you can't scan right to left.
         *
         * **Parallelism:** not worth it. n ≤ 500 is far below thread start-up cost. In general, "nearest
         * smaller-or-equal" can be split into chunks: solve each chunk locally, then resolve the unanswered items
         * at chunk edges against the chunks to their right. That fix-up step is sequential, and the whole thing is
         * memory-bound, so even with huge inputs the speedup is modest. A simple single pass usually wins.
         *
         * **Real-world:** monotonic stacks/deques appear in stock-span and "next lower price" indicators, in
         * sliding-window min/max for monitoring (rolling max latency), in skyline and histogram rectangle
         * computations, and in the shunting-yard algorithm in parsers. In production the input is often a stream,
         * which favors the left-to-right form that resolves items as new data arrives.
         */
        fun finalPrices(prices: IntArray): IntArray {
            val index = mutableMapOf<Int, Int>()
            val queue = ArrayDeque<Int>()

            (prices.lastIndex downTo 0).forEach { idx ->
                val price = prices[idx]

                while (queue.isNotEmpty() && queue.last() > price) {
                    queue.removeLast()
                }
                if (queue.isNotEmpty()) index[idx] = queue.last()
                queue.addLast(price)
            }

            return prices.mapIndexed { idx, i ->
                i - index.getOrDefault(idx, 0)
            }.toIntArray()
        }

        /**
         * ## Reference (lt-ref) — monotonic stack (next smaller-or-equal element)
         *
         * **Restatement:** for every item `i`, find the *first* item to its right whose price is `<= prices[i]`.
         * If one exists, item `i` costs `prices[i] - prices[j]`; otherwise it costs `prices[i]`. Return all final
         * costs.
         *
         * **Pattern:** "for each element, find the nearest element to one side that satisfies a comparison" is the
         * textbook use of a **monotonic stack**. The brute force rescans the right side for every `i` (O(n²)); the
         * stack keeps exactly the elements that are still *waiting* for their answer, so each element is touched a
         * constant number of times.
         *
         * ### Intuition
         * Walk left to right and keep a stack of indices that have not yet found their discount. Their prices are
         * strictly increasing from bottom to top (if a smaller-or-equal price had come after one of them, that one
         * would already be resolved). When a new price `p` arrives, every waiting index on top with price `>= p`
         * has just met its *first* smaller-or-equal item to the right — `p` — so pop it and apply the discount.
         * Then `p` itself starts waiting. Whatever is left on the stack at the end never gets a discount.
         *
         * ### Core concepts
         * - **Monotonic stack invariant** — the stack's values stay sorted (here strictly increasing bottom→top).
         *   It is what guarantees that once the top is not resolved by `p`, nothing below it can be either.
         * - **Resolve-on-arrival** — an element's answer is decided the moment the first qualifying element shows
         *   up; because we scan in order, "first one that pops me" == "nearest to my right".
         * - **Amortized analysis** — the inner `while` looks quadratic, but each index is pushed once and popped at
         *   most once, so the total pop work over the whole scan is ≤ n.
         * - **Indices vs. values on the stack** — store indices when you must write the answer back to a position
         *   (as here); the value is always one array lookup away.
         *
         * ### Approach
         * 1. `ans = prices.copyOf()` — the default answer is "no discount".
         * 2. For each index `i` left to right:
         *    - while the stack is non-empty and `prices[top] >= prices[i]`: pop `top`, `ans[top] -= prices[i]`.
         *    - push `i`.
         * 3. Return `ans` (indices still on the stack keep their full price).
         *
         * ### Complexity
         * O(n) time / O(n) space.
         * - Time: each index is pushed exactly once and popped at most once → O(n) total across all loops.
         * - Space: the stack can hold all n indices (strictly increasing input such as
         *   `[1,2,3,4,5]`); the output array is required anyway.
         *
         * ### Common pitfalls
         * - **`>=` vs `>`** — the statement says `prices[j] <= prices[i]`, so equal prices *do* discount. Popping only
         *   on `>` leaves `[3,3,3]` as `[3,3,3]` instead of `[0,0,3]`.
         * - **"First" not "smallest"** — the discount is the *nearest* qualifying price, not the minimum to the
         *   right: `[9,5,1,4]` → item 0 is discounted by 5, not 1.
         * - **Forgetting leftovers** — indices never popped get no discount; starting from a copy of `prices`
         *   handles that for free (no need to drain the stack).
         * - **Mutating the input** — writing into `prices` directly works on LeetCode but surprises callers; copy
         *   first.
         */
        fun referenceSolution(prices: IntArray): IntArray {
            val ans = prices.copyOf()
            val waiting = ArrayDeque<Int>()

            for (i in prices.indices) {
                while (waiting.isNotEmpty() && prices[waiting.last()] >= prices[i]) {
                    ans[waiting.removeLast()] -= prices[i]
                }
                waiting.addLast(i)
            }
            return ans
        }

    }
}
