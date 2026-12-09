package leetcode.sliding_window

import leetcode.ProblemTest
import leetcode.args
import leetcode.expects
import leetcode.testCases
import org.junit.jupiter.api.Nested
import kotlin.test.Test

/**
 * 424. Longest Repeating Character Replacement  (https://leetcode.com/problems/longest-repeating-character-replacement/)
 *
 * You are given a string `s` and an integer `k`. You can choose any character of the string and change it to any other
 * uppercase English character. You can perform this operation at most `k` times.
 *
 * Return the length of the longest substring containing the same letter you can get after performing the above
 * operations.
 *
 * Constraints:
 * - 1 <= s.length <= 10^5
 * - s consists of only uppercase English letters.
 * - 0 <= k <= s.length
 */
typealias I0424 = (String, Int) -> Int

class I0424characterReplacement {

    @Nested
    inner class Solution : ProblemTest<I0424> {

        override val cases = testCases<I0424>(
            args("ABAB", 2) expects 4,
            args("AABABBA", 1) expects 4,
            args("A", 0) expects 1,                     // single element, no budget
            args("B", 0) expects 1,                     // single element that isn't 'A', k = 0
            args("ABCDE", 0) expects 1,                 // all distinct, k = 0
            args("AAAB", 0) expects 3,                  // k = 0, answer is the longest run
            args("AAAA", 2) expects 4,                  // all equal, unused budget
            args("ABCD", 4) expects 4,                  // k = n, whole string
            args("BAAAB", 2) expects 5,                 // replacements at both ends
            args("ABAABAAA", 1) expects 6,              // best window drops the first replaced char, keeps a later one
            args("ZYZZYZ", 1) expects 4,                // letters at the end of the alphabet
        )

        @Test
        fun test() = check(::characterReplacement)

        fun characterReplacement(s: String, k: Int): Int {
            var best = 0

            s.toSet().forEach { c ->
                var budget = k // replacements left inside the window [l, r]
                var l = 0

                for (r in s.indices) {
                    if (s[r] != c) budget--       // absorb s[r], paying 1 if it isn't c

                    while (budget < 0) {          // over budget: drop from the left until one replacement is freed
                        if (s[l] != c) budget++
                        l++
                    }

                    best = maxOf(best, r - l + 1) // window is valid here
                }
            }

            return best
        }

    }
}
