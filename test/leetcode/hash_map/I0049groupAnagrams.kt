package leetcode.hash_map

import leetcode.ProblemTest
import leetcode.expectsAnyOrder
import leetcode.testCases
import org.junit.jupiter.api.Nested
import kotlin.test.Test

/**
 * 49. Group Anagrams  (https://leetcode.com/problems/group-anagrams/)
 *
 * Given an array of strings `strs`, group the anagrams together. You can return the answer in any order.
 *
 * Constraints:
 * - 1 <= strs.length <= 10^4
 * - 0 <= strs[i].length <= 100
 * - strs[i] consists of lowercase English letters.
 */
typealias I0049 = (Array<String>) -> List<List<String>>

class I0049groupAnagrams {

    @Nested
    inner class Solution : ProblemTest<I0049> {

        override val cases = testCases<I0049>(
            """["eat","tea","tan","ate","nat","bat"]""" expectsAnyOrder """[["bat"],["nat","tan"],["ate","eat","tea"]]""",
            """[""]""" expectsAnyOrder """[[""]]""",
            """["a"]""" expectsAnyOrder """[["a"]]""",
            """["","b",""]""" expectsAnyOrder """[["",""],["b"]]""",                  // several empty strings group together
            """["abc","bca","cab","abc"]""" expectsAnyOrder """[["abc","bca","cab","abc"]]""", // exact duplicates kept, single group
            """["a","b","c"]""" expectsAnyOrder """[["a"],["b"],["c"]]""",            // all distinct, no grouping
            """["aab","abb","ab"]""" expectsAnyOrder """[["aab"],["abb"],["ab"]]""",  // same letter set, different counts
            """["abbbbbbbbbbb","aaaaaaaaaaab"]""" expectsAnyOrder """[["abbbbbbbbbbb"],["aaaaaaaaaaab"]]""", // counts 1/11 vs 11/1: key needs a separator
            """["zyx","xyz","ayz"]""" expectsAnyOrder """[["zyx","xyz"],["ayz"]]""",  // last alphabet slot ('z') used
        )

        @Test
        fun test() = check(::groupAnagrams)

        /**
         * ## Analysis (lt-check) — verified: 3 official + 6 added cases
         *
         * Let `n = strs.size`, `k = max strs[i].length` (≤ 100), alphabet `Σ = 26`.
         *
         * **Time — O(n·(k + Σ)) for the counting/keying, plus O(Σ gᵢ²) for the merges; worst case O(n²).**
         * - Per string: fill a 26-slot histogram in O(k), then `joinToString("#")` builds a key in O(Σ).
         * - The hidden cost is `merge(..) { current, toAdd -> current + toAdd }`: `List + List` allocates a *new*
         *   list and copies `current` every time. A group that ends with `g` members costs 1 + 2 + … + g = O(g²)
         *   copies. If all 10⁴ strings are anagrams of each other that is ~5·10⁷ element copies — still passes,
         *   but it is quadratic, not linear. (Your stat note says O(n) — the counting part is, the merge isn't.)
         * - Hash map ops are O(Σ) each (hashing / comparing a key of ~26 numbers), already counted above.
         *
         * **Space — O(n·k) output + O(n·Σ) keys.** Working space per string is the 26-int histogram (O(1)), but
         * the map keeps one key string per distinct group, and the intermediate immutable lists are garbage
         * whose total allocation is O(Σ gᵢ²) over the run (peak live is still O(n)).
         *
         * **Optimal: O(n·k) time / O(n·k) space** (each character must be read at least once; output is n strings).
         * Yours reaches it for the keying, but not overall because of the copy-on-merge. The one-line fix is
         * `counter.getOrPut(key) { mutableListOf() }.add(str)` with `MutableMap<String, MutableList<String>>` —
         * amortized O(1) append, total O(n·(k + Σ)).
         *
         * **Correctness.** Two strings are anagrams iff their letter histograms are equal, so the histogram is a
         * canonical *signature* of the equivalence class. The `"#"` separator matters: without it counts `[1,11,…]`
         * and `[11,1,…]` would both serialize to `"111…"` — the added `abbbbbbbbbbb` / `aaaaaaaaaaab` case probes
         * exactly that. Empty strings get the all-zero key and group together; duplicates are kept. Group order
         * is `LinkedHashMap` insertion order, which the problem doesn't require (hence `expectsAnyOrder`).
         *
         * **Pattern: group by canonical key** (a.k.a. hashing by signature / equivalence-class bucketing). Reduce
         * each item to a representative that is equal iff the items are "the same", then bucket in a hash map.
         * Idiomatic Kotlin for this is `strs.groupBy { signature(it) }.values.toList()`.
         *
         * **Alternatives.**
         * - *Sorted-string key*: `String(str.toCharArray().apply { sort() })` — O(k log k) per string, simpler,
         *   independent of alphabet size (works for Unicode). Faster in practice here since k ≤ 100 and the key
         *   is shorter than a 26-number join.
         * - *Prime-product key*: map letters to primes and multiply — O(k), but overflows `Long` for k = 100;
         *   needs `BigInteger` or modular hashing with collision risk. A nice trick, not a good engineering choice.
         * - *Pack the histogram* into a compact key (e.g. `CharArray(26) { count.toChar() }` → `String`) to avoid
         *   the separator and shrink keys — same Big-O, smaller constants.
         * Nothing beats O(n·k): every character has to be inspected.
         *
         * **Parallelism.** Embarrassingly parallel in shape — it is a map (compute key) + reduce (group) — so it
         * maps directly onto `parallelStream().collect(groupingByConcurrent(..))` or a MapReduce shuffle. At
         * n ≤ 10⁴ with ≤ 100 chars each the whole thing is ~1 MB of work; thread start-up and concurrent-map
         * contention would dominate. Worth it only at data-pipeline scale.
         *
         * **Real world.** This is literally MapReduce's shuffle phase (key → bucket), SQL `GROUP BY`, and the
         * basis of deduplication/fuzzy matching: normalize a record into a canonical key (lower-cased, sorted
         * tokens, stripped punctuation, content hash) and bucket on it. The lesson of the merge bug transfers too:
         * accidental copy-on-append in a hot loop is a classic source of quadratic slowdowns in production.
         */
        fun groupAnagrams(strs: Array<String>): List<List<String>> {
            val counter = mutableMapOf<String, List<String>>()
            fun Char.lcIndex() = this - 'a'
            strs.forEach { str ->
                val index = IntArray('z'.lcIndex() + 1) { 0 }
                str.forEach { c -> index[c.lcIndex()] += 1 }
                counter.merge(index.joinToString("#"), listOf(str)) { current, toAdd -> current + toAdd }
            }
            return counter.values.toList()
        }

    }
}
