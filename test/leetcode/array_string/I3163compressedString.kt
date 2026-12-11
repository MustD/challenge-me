package leetcode.array_string

import leetcode.ProblemTest
import leetcode.expects
import leetcode.testCases
import org.junit.jupiter.api.Nested
import kotlin.test.Test

/**
 * 3163. String Compression III  (https://leetcode.com/problems/string-compression-iii/)
 *
 * Given a string `word`, compress it using the following algorithm:
 * - Begin with an empty string `comp`. While `word` is not empty, use the following operation:
 *   - Remove a maximum length prefix of `word` made of a single character `c` repeating at most 9 times.
 *   - Append the length of the prefix followed by `c` to `comp`.
 *
 * Return the string `comp`.
 *
 * Constraints:
 * - 1 <= word.length <= 2 * 10^5
 * - word consists only of lowercase English letters.
 */
typealias I3163 = (String) -> String

class I3163compressedString {

    @Nested
    inner class Solution : ProblemTest<I3163> {

        override val cases = testCases<I3163>(
            "abcde" expects "1a1b1c1d1e",
            "aaaaaaaaaaaaaabb" expects "9a5a2b",
            "a" expects "1a",                                   // single char, n = 1
            "aaaaaaaaa" expects "9a",                           // run of exactly 9: no empty "0a" tail
            "aaaaaaaaaa" expects "9a1a",                        // run of 10: split just past the cap
            "aaaaaaaaaaaaaaaaaa" expects "9a9a",                // run of 18: multiple of 9, two full chunks
            "abbbbbbbbbbb" expects "1a9b2b",                    // final run > 9: flushed after the loop
            "abaab" expects "1a1b2a1b",                         // same char in separate runs is not merged
        )

        @Test
        fun test() = check(::compressedString)

        /**
         * ## Analysis (lt-check) — verified: 2 official + 6 added cases
         *
         * **Pattern:** run-length encoding (RLE) by a single linear scan with a "flush on change"
         * accumulator (`prev` + `count`), plus a final flush after the loop for the last run. The
         * 9-cap is handled at flush time by splitting a run into `count / 9` full chunks and one
         * `count % 9` remainder.
         *
         * **Time:** O(n). Every character is visited once by the `forEach`; `dump` emits work
         * proportional to its output (≈ count / 9 + 1 pairs), and the total output is at most 2n
         * chars, so all `dump` calls together are O(n). Best = average = worst.
         *
         * **Space:** O(n). The output itself is up to 2n chars (`"abcde"` → 10 chars), which is
         * unavoidable. On top of that the implementation holds the result three times in a row:
         * `MutableList<Char>` (an array of references — Chars are boxed; ASCII ones come from
         * `Character`'s cache, so no per-char allocation, but each slot is still a 4–8-byte
         * reference instead of a 2-byte char), then `toCharArray()` copies it, then
         * `concatToString()` copies again. Still O(n), but ~3x the constant factor of a
         * `StringBuilder`, which grows a char buffer in place and produces the String once.
         *
         * **Optimal:** O(n) time / O(1) auxiliary space (beyond the O(n) output) — the time
         * matches; the space reaches the same bound asymptotically, only the constant is larger.
         * O(n) time is a lower bound: every character must be read to know the runs.
         *
         * **Correctness notes:**
         * - The `count % 9 > 0` guard is what stops a run of exactly 9 or 18 from emitting a bogus
         *   `"0a"` tail — the `"aaaaaaaaa"` and 18-`a` cases probe that.
         * - The trailing `dump(count, prev)` after the loop is essential: the last run never sees a
         *   "character changed" event (`"abbbbbbbbbbb"` → `"1a9b2b"` probes a last run > 9).
         * - Greedy chunking is exactly what the statement prescribes ("maximum length prefix, at
         *   most 9"), so splitting a run into full 9-chunks first and the remainder last matches it.
         * - `if (word.isEmpty())` is unreachable under the constraints (`n >= 1`), but it keeps
         *   `word.first()` safe — a reasonable defensive guard.
         *
         * **Alternative approaches:**
         * - *Cap inside the loop* — extend the "same char" condition to `current == prev && count < 9`,
         *   so a run is flushed the moment it hits 9. Then every flush is a single `count` digit and
         *   no `/` or `%` is needed; it reads closer to the statement's wording. Same O(n).
         * - *Two pointers over runs* — `i` at the run start, `j` advances while `word[j] == word[i]
         *   && j - i < 9`, append `"${j - i}${word[i]}"`, set `i = j`. No separate final flush,
         *   which removes the classic "forgot the last run" bug by construction.
         * - Either way, `buildString { append(...) }` / `StringBuilder` is the idiomatic buffer.
         *   Nothing asymptotically better exists.
         *
         * **Parallelism:** not worth it here. You could split `word` into P chunks and RLE each in
         * parallel, but runs crossing a chunk boundary must be merged, and merging changes the
         * 9-chunking of the merged run (a 5-run + 7-run becomes 9 + 3, not 5 + 7), so the fix-up
         * must re-encode the boundary runs. The work is a memory-bound byte scan, and n ≤ 2·10^5
         * finishes in well under a millisecond — thread start-up alone would dominate. On
         * multi-GB inputs a chunked parallel RLE with boundary fix-up does scale nearly linearly.
         *
         * **Real-world:** RLE with a bounded count field is everywhere — PackBits (TIFF), BMP/PCX
         * RLE, fax (CCITT) and the RLE/bit-packing hybrid in Parquet and other columnar stores. The
         * 9-cap is the toy version of a fixed-width length field (e.g. PackBits' max run of 128):
         * longer runs must be split, exactly like `dump` does. Production encoders also switch to
         * "literal" blocks for non-repeating data, because plain RLE doubles its size (as `"abcde"`
         * → `"1a1b1c1d1e"` shows).
         */
        fun compressedString(word: String): String {
            if (word.isEmpty()) return ""

            val result = mutableListOf<Char>()
            fun dump(count: Int, char: Char) {
                repeat(count / 9) {
                    result.addLast('9')
                    result.addLast(char)
                }
                val rest = count % 9
                if (rest > 0) {
                    result.addLast(rest.digitToChar())
                    result.addLast(char)
                }
            }

            var count = 1
            var prev = word.first()
            (1..word.lastIndex).forEach { idx ->
                val current = word[idx]
                if (current == prev) {
                    count++
                } else {
                    dump(count, prev)
                    prev = current
                    count = 1
                }
            }
            dump(count, prev)

            return result.toCharArray().concatToString()
        }

    }
}
