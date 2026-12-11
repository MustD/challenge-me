package leetcode.linked_list

import leetcode.ProblemTest
import leetcode.args
import leetcode.expects
import leetcode.testCases
import leetcode.utils.ListNode
import org.junit.jupiter.api.Nested
import kotlin.test.Test

/**
 * 3217. Delete Nodes From Linked List Present in Array  (https://leetcode.com/problems/delete-nodes-from-linked-list-present-in-array/)
 *
 * You are given an array of integers `nums` and the `head` of a linked list. Return the `head` of the modified linked
 * list after removing all nodes from the linked list that have a value that exists in `nums`.
 *
 * Constraints:
 * - 1 <= nums.length <= 10^5
 * - 1 <= nums[i] <= 10^5
 * - All elements in nums are unique.
 * - The number of nodes in the given list is in the range [1, 10^5].
 * - 1 <= Node.val <= 10^5
 * - The input is generated such that there is at least one node in the linked list that has a value not present in nums.
 */
typealias I3217 = (IntArray, ListNode?) -> ListNode?

class I3217modifiedList {

    @Nested
    inner class Solution : ProblemTest<I3217> {

        override val cases = testCases<I3217>(
            args("[1,2,3]", "[1,2,3,4,5]") expects "[4,5]",
            args("[1]", "[1,2,1,2,1,2]") expects "[2,2,2]",
            args("[5]", "[1,2,3,4]") expects "[1,2,3,4]",
            args("[1]", "[2]") expects "[2]",                                  // single node, kept
            args("[1]", "[1,1,1,2]") expects "[2]",                            // run of removals at the head
            args("[3]", "[1,2,3]") expects "[1,2]",                            // removal at the tail
            args("[2,3]", "[1,2,3,3,2,4]") expects "[1,4]",                    // consecutive removals in the middle
            args("[1,2,3,4]", "[1,2,3,4,5]") expects "[5]",                    // only the last node survives
            args(
                "[1,2,3,4,5,6]",
                "[7,7,7]"
            ) expects "[7,7,7]",                // nums larger than list, duplicate values kept
            args("[100000]", "[100000,1,100000]") expects "[1]",               // max values at both ends
        )

        @Test
        fun test() = check(::modifiedList)

        /**
         * ## Analysis (lt-check) — verified: 3 official + 7 added cases
         *
         * **Time: O(n + m)** — `nums.toSet()` is O(n) expected (hashing n boxed Ints), then one pass over the m list
         * nodes with an O(1) expected `in` lookup each. Best = average = worst (every node is visited once whatever
         * the data); worst-case hashing is O(n·m) only under adversarial collisions, irrelevant for Ints.
         *
         * **Space: O(n)** auxiliary for the `HashSet` (plus one dummy node). The list is relinked in place — no new
         * nodes, no recursion, so no stack depth to count.
         *
         * **Optimal: O(n + m) time / O(n) space** — reached. Every node must be inspected and every value of `nums`
         * must be read at least once, so O(n + m) is a lower bound; membership needs some lookup structure over
         * `nums` (sorting it in place would trade space for O(n log n) time).
         *
         * **Correctness.** Invariant: `prev` is always the last *kept* node (initially the dummy), and
         * `prev.next == current`. On a deleted node only `prev.next` is rewired and `prev` stays put — that is what
         * makes runs of consecutive deletions (`[1,1,1,2]`, `[2,3,3,2]`) work: each skipped node is bypassed from the
         * same `prev`. On a kept node `prev` advances. The dummy node removes the "head itself is deleted" special
         * case, so head runs and tail deletions need no extra branches. The early `return head` is never hit under
         * the constraints (both sizes ≥ 1) — harmless defensive code.
         *
         * Small style note: `current = current.next` appears in both branches and could be hoisted after the `if`.
         *
         * **Pattern:** *sentinel (dummy) head + prev/current pointer deletion* on a singly linked list, combined with
         * *hash-set membership* for O(1) "should I delete this?". The same template solves 203 (Remove Linked List
         * Elements), 82/83 (remove duplicates) — only the predicate changes.
         *
         * **Alternatives.**
         * - `BooleanArray(100_001)` indexed by value instead of `HashSet<Int>`: same O(n + m) but no boxing or
         *   hashing, ~100 KB fixed — typically several times faster on LeetCode. Trades generality (needs a small
         *   bounded value range) for constant factors. Many Java/Kotlin submissions in the top percentile do this.
         * - Single-pointer variant: `var node = dummy; while (node.next != null) if (node.next.val in set)
         *   node.next = node.next.next else node = node.next` — identical logic, one variable fewer.
         * - Recursive `head.next = modifiedList(nums, head.next); return if (head.val in set) head.next else head` —
         *   elegant but O(m) stack depth; with m = 10^5 it risks `StackOverflowError` on the JVM.
         *
         * **Parallelism.** Not worth it. Walking a linked list is inherently sequential (pointer chasing — you can't
         * jump to the middle without traversing), and 10^5 nodes take well under a millisecond. Building the set
         * could be parallelised, but it is a tiny fraction of an already-trivial cost; thread start-up would dominate.
         * If the data were an array instead, a parallel `filter` (partition, filter chunks, concatenate) would scale
         * — the linked-list layout is the bottleneck, not the algorithm.
         *
         * **Real world.** "Filter a stream against a blocklist/denylist set" is everywhere: dropping banned user IDs
         * from a feed, removing revoked tokens, purging evicted keys from an intrusive LRU list (cf.
         * `src/cases/cache/LruCache.kt`). In production the set is often a Bloom filter or bitmap when it is huge,
         * and the "list" is usually a stream processed in one pass — exactly this O(1)-per-element shape.
         */
        fun modifiedList(nums: IntArray, head: ListNode?): ListNode? {
            if (nums.isEmpty() || head == null) return head

            val index = nums.toSet()
            val dummy = ListNode(0)
            dummy.next = head

            var prev = dummy
            var current = dummy.next
            while (current != null) {
                if (current.`val` in index) {
                    prev.next = current.next
                    current = current.next
                } else {
                    prev = current
                    current = current.next
                }
            }
            return dummy.next
        }

    }
}
