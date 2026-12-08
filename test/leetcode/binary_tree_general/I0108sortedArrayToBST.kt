package leetcode.binary_tree_general

import leetcode.ProblemTest
import leetcode.expects
import leetcode.expectsAnyOf
import leetcode.testCases
import leetcode.utils.TreeNode
import org.junit.jupiter.api.Nested
import kotlin.test.Test

/**
 * 108. Convert Sorted Array to Binary Search Tree  (https://leetcode.com/problems/convert-sorted-array-to-binary-search-tree/)
 *
 * Given an integer array nums where the elements are sorted in ascending order, convert it to a height-balanced
 * binary search tree.
 *
 * Constraints:
 * - 1 <= nums.length <= 10^4
 * - -10^4 <= nums[i] <= 10^4
 * - nums is sorted in a strictly increasing order.
 */
typealias I0108 = (IntArray) -> TreeNode?

class I0108sortedArrayToBST {

    @Nested
    inner class Solution : ProblemTest<I0108> {

        override val cases = testCases<I0108>(
            "[-10,-3,0,5,9]".expectsAnyOf("[0,-3,9,-10,null,5]", "[0,-10,5,null,-3,null,9]"),
            "[1,3]".expectsAnyOf("[3,1]", "[1,null,3]"),
            "[0]" expects "[0]",                                       // single element (min length)
            "[1,2,3]" expects "[2,1,3]",                               // odd length: unique answer, right half starts at mid+1 > 0
            "[-10000,10000]".expectsAnyOf("[10000,-10000]", "[-10000,null,10000]"), // value boundaries
            "[1,2,3,4]".expectsAnyOf(
                // even length: every height-balanced shape
                "[2,1,3,null,null,null,4]", "[2,1,4,null,null,3]",
                "[3,2,4,1]", "[3,1,4,null,2]",
            ),
            "[1,2,3,4,5,6,7]" expects "[4,2,6,1,3,5,7]",               // perfect tree: subranges not starting at 0
            "[-7,-6,-5,-4,-3,-2,-1,0,1,2,3,4,5,6,7]" expects
                    "[0,-4,4,-6,-2,2,6,-7,-5,-3,-1,1,3,5,7]",             // perfect depth-4 tree, negatives
            "[1,2,3,4,5]".expectsAnyOf(
                // odd length whose halves are even: every height-balanced shape
                "[2,1,4,null,null,3,5]", "[3,1,4,null,2,null,5]", "[3,1,5,null,2,4]",
                "[3,2,4,1,null,null,5]", "[3,2,5,1,null,4]", "[4,2,5,1,3]",
            ),
            "[-10000,-9999,-9998,-9997,-9996,-9995]".expectsAnyOf(
                // even length at the min-value boundary: every height-balanced shape
                "[-9998,-10000,-9996,null,-9999,-9997,-9995]", "[-9998,-9999,-9996,-10000,null,-9997,-9995]",
                "[-9997,-9999,-9996,-10000,-9998,null,-9995]", "[-9997,-9999,-9995,-10000,-9998,-9996]",
            ),
            """
                [-31,-30,-29,-28,-27,-26,-25,-24,-23,-22,-21,-20,-19,-18,-17,-16,
                 -15,-14,-13,-12,-11,-10,-9,-8,-7,-6,-5,-4,-3,-2,-1,0,
                 1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,16,
                 17,18,19,20,21,22,23,24,25,26,27,28,29,30,31]
            """ expects """
                [0,-16,16,-24,-8,8,24,-28,-20,-12,-4,4,12,20,28,
                 -30,-26,-22,-18,-14,-10,-6,-2,2,6,10,14,18,22,26,30,
                 -31,-29,-27,-25,-23,-21,-19,-17,-15,-13,-11,-9,-7,-5,-3,-1,
                 1,3,5,7,9,11,13,15,17,19,21,23,25,27,29,31]
            """,                                                       // larger: 63 nodes, perfect depth-6 tree (unique)
        )

        @Test
        fun test() = check(::sortedArrayToBST)

        /**
         * ## Analysis (lt-check) — verified: 2 official + 9 added cases
         *
         * **Pattern:** divide and conquer on index ranges — "pick the middle as root, recurse on both halves". The
         * same template builds a balanced tree from any sorted sequence (LeetCode 109 does it from a linked list, 1382
         * re-balances an existing BST via its in-order traversal).
         *
         * **Time — O(n).** Every index becomes exactly one node, and each `dfs` call does O(1) work beyond its two
         * recursive calls (one `IntRange` + one `Pair` allocation, a `TreeNode`). Recurrence `T(n) = 2T(n/2) + O(1)`
         * → O(n); there are n non-empty calls plus n + 1 empty-range calls that return immediately. Best = worst.
         *
         * **Space — O(log n) auxiliary, O(n) output.** The recursion depth is the height of the tree being built,
         * `⌊log₂ n⌋ + 1` (≈ 14 frames for n = 10^4), because each call halves the range. The n `TreeNode`s are the
         * required output, not working space — so the "O(n) space" in your stat-comment is O(n) *total*, but the
         * auxiliary cost is only logarithmic. Nothing is copied: passing an index range instead of
         * `nums.copyOfRange(...)` is what keeps the per-call cost O(1) (slicing would make it O(n log n) time and
         * O(n) extra memory).
         *
         * **Optimal: O(n) time / O(log n) space** — reached. Ω(n) is unavoidable since n nodes must be created; the
         * O(log n) stack is the height of any balanced tree, so an iterative version with an explicit stack has the
         * same bound.
         *
         * **Correctness.**
         * - *BST property*: everything in `lo..mid-1` is < `nums[mid]` < everything in `mid+1..hi` because the array
         *   is strictly increasing, and the recursion preserves this at every level.
         * - *Height balance*: the two halves differ in size by at most 1 (`mid - lo` vs. `hi - mid`), and by induction
         *   subtrees of sizes k and k+1 built this way differ in height by at most 1.
         * - *The mid detail*: `lo + (hi - lo) / 2` is the **lower** middle on an even-length range, so `[1,3]` yields
         *   `[1,null,3]` and every even split puts the extra element in the right half. The upper middle
         *   (`lo + (hi - lo + 1) / 2`) is equally valid — hence the `expectsAnyOf` cases. Writing `(lo + hi) / 2`
         *   would also be fine here (indices ≤ 10^4 can't overflow), but `lo + (hi - lo) / 2` is the habit that
         *   matters in binary search on large ranges.
         * - *Base case*: `range.isEmpty()` catches both `lo..mid - 1` when `mid == lo` and `mid + 1..hi` when
         *   `mid == hi`, so there is no off-by-one at the leaves. Note `lo..mid - 1` parses as
         *   `lo..(mid - 1)` — arithmetic binds tighter than `..`, which is why it works without parentheses.
         *   The common bug here (likely the "mid pattern error" you hit) is mixing conventions: using a half-open
         *   `[lo, hi)` mid with closed-range recursion, or recursing on `lo..mid` — which never shrinks a
         *   2-element range and loops forever.
         *
         * **Alternatives.**
         * - *Slice copies* (`nums.copyOfRange(0, mid)`) — simplest to read, but O(n log n) time and O(n) extra memory.
         * - *In-order simulation* — build the tree shape by size with a shared cursor that walks `nums` left to right
         *   (`build(size)` = left `build(size/2)`, take `nums[i++]`, right `build(...)`). Same O(n)/O(log n); its
         *   advantage is that it only needs **sequential** access, which is exactly how LeetCode 109 reaches O(n)
         *   on a linked list where you can't index a midpoint.
         * - *Iterative BFS/stack of (node, lo, hi) frames* — same bounds, avoids recursion; only worth it in languages
         *   with tiny stacks.
         *
         * **Parallelism.** The two subtrees are fully independent — a textbook fork/join task (`ForkJoinPool`,
         * `coroutineScope { async { left }; async { right } }`) with a sequential cutoff at, say, 10^4 elements. But
         * each node costs a few nanoseconds of allocation; for n ≤ 10^4 the whole build takes microseconds, far below
         * task-spawn overhead, and allocation-heavy work is bounded by memory bandwidth/GC anyway. Parallelism only
         * pays off for millions of elements, and then the speedup is capped by the allocator, not the cores.
         *
         * **Real-world.** Bulk-loading balanced search structures from sorted data: building a B-tree / LSM-tree
         * index bottom-up from a sorted run (SSTable compaction), constructing a static balanced BST or Eytzinger
         * layout for cache-friendly lookups, building k-d trees by median split, and `TreeMap`'s own
         * `buildFromSorted` used by `TreeMap(SortedMap)` — exactly this middle-as-root recursion, O(n) instead of n
         * O(log n) inserts with rebalancing.
         */
        fun sortedArrayToBST(nums: IntArray): TreeNode? {
            fun dfs(range: IntRange): TreeNode? {
                if (range.isEmpty()) return null
                val [lo, hi] = range.first to range.last
                val mid = lo + (hi - lo) / 2
                val node = TreeNode(nums[mid])
                node.left = dfs(lo..mid - 1)
                node.right = dfs(mid + 1..hi)
                return node
            }
            return dfs(nums.indices)
        }

    }
}
