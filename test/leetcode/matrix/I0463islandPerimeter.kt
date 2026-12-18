package leetcode.matrix

import leetcode.ProblemTest
import leetcode.expects
import leetcode.testCases
import org.junit.jupiter.api.Nested
import kotlin.concurrent.atomics.AtomicInt
import kotlin.test.Test

/**
 * 463. Island Perimeter  (https://leetcode.com/problems/island-perimeter/)
 *
 * You are given row x col grid representing a map where grid[i][j] = 1 represents land and grid[i][j] = 0 represents
 * water.
 *
 * Grid cells are connected horizontally/vertically (not diagonally). The grid is completely surrounded by water, and
 * there is exactly one island (i.e., one or more connected land cells).
 *
 * The island doesn't have "lakes", meaning the water inside isn't connected to the water around the island. One cell
 * is a square with side length 1. The grid is rectangular, width and height don't exceed 100. Determine the perimeter
 * of the island.
 *
 * Constraints:
 * - row == grid.length
 * - col == grid[i].length
 * - 1 <= row, col <= 100
 * - grid[i][j] is 0 or 1.
 * - There is exactly one island in grid.
 */
typealias I0463 = (Array<IntArray>) -> Int

class I0463islandPerimeter {

    @Nested
    inner class Solution : ProblemTest<I0463> {

        override val cases = testCases<I0463>(
            "[[0,1,0,0],[1,1,1,0],[0,1,0,0],[1,1,0,0]]" expects 16,
            "[[1]]" expects 4,
            "[[1,0]]" expects 4,
            "[[0,0],[0,1]]" expects 4,                       // land at the very last cell (bottom-right edge)
            "[[0,0,0],[0,1,0],[0,0,0]]" expects 4,           // single cell surrounded by water inside the grid
            "[[1,1],[1,1]]" expects 8,                       // all land, every cell has shared edges
            "[[1,1,1,1]]" expects 10,                        // single row: only horizontal neighbours
            "[[1],[1],[1]]" expects 8,                       // single column: only vertical neighbours
            "[[1,1,1],[1,0,1]]" expects 12,                  // U-shape: concave notch open to the border
            "[[0,1,0],[1,1,1],[0,1,0]]" expects 12,          // plus: centre cell has all 4 neighbours
        )

        @Test
        fun test() = check(
            ::islandPerimeter,
            ::referenceSolution,
        )

        /**
         * ## Analysis (lt-check) — verified: 3 official + 7 added cases
         *
         * **Time:** O(R·C) — every cell is visited once by the nested `forEachIndexed`; each land cell does 4
         * constant-time neighbour probes (`getOrNull` twice each). Best = worst: the scan never exits early.
         *
         * **Space:** O(1) auxiliary — one counter, no recursion, no visited set. (Small constant-factor caveat:
         * `doIfOne` is not `inline`, so every call allocates a lambda object; up to 5 per land cell. Still O(1) live
         * memory, just GC churn. Marking `doIfOne` `inline` would remove it.)
         *
         * **Optimal:** O(R·C) time / O(1) space — reached. Any algorithm must at least locate the island, and in the
         * worst case that means reading every cell, so nothing asymptotically better exists.
         *
         * **Correctness:** each land cell contributes 4 edges, minus 1 for every land neighbour; an edge between two
         * land cells is therefore subtracted once from each side, removing exactly that shared edge (2 sides) from
         * the count. Out-of-bounds neighbours come back `null` from `getOrNull`, so `== 1` is false and border edges
         * correctly count as perimeter — a tidy way to avoid explicit bounds checks. The "no lakes" guarantee is not
         * actually relied on: the formula counts land/water edges, so inner lake shores would be counted too (which
         * is the right answer by the usual definition anyway).
         *
         * **Pattern:** grid neighbour counting / "contribution per cell" — instead of tracing the boundary, sum a
         * local quantity over cells. Close relative: `perimeter = 4·land − 2·sharedEdges`, where you only look
         * right and down so each shared edge is counted exactly once (half the neighbour probes).
         *
         * **Style note:** `AtomicInt` is not needed — nothing here is concurrent. A plain `var acc = 0` captured by
         * the lambdas works in Kotlin (closures may mutate captured `var`s), or `grid.indices.sumOf { r -> ... }`
         * keeps it expression-style without mutation.
         *
         * **Alternatives:**
         * - DFS/BFS from the first land cell, adding 1 for each step into water/out of bounds: O(R·C) to find the
         *   start + O(island) traversal, but O(island) extra space (visited marks + stack/recursion depth up to
         *   R·C = 10⁴ — enough to risk a deep recursion). Worse on space, only useful if you need to explore
         *   components anyway (e.g. multiple islands).
         * - Row-wise edge counting: perimeter = number of 0↔1 transitions along every row and every column
         *   (padding with 0 at both ends). Same complexity, branch-light, friendly to SIMD/bit tricks.
         *
         * **Parallelism:** the sum is embarrassingly parallel — split rows into bands, each thread sums its band
         * (neighbour probes only read), then add the partials. That is where an `AtomicInt`/reduction would make
         * sense. But at ≤ 100×100 = 10⁴ cells the whole scan takes microseconds; thread start-up dominates, so the
         * realistic speedup is < 1. Only for megapixel rasters would banded scanning pay off (bounded by memory
         * bandwidth rather than core count).
         *
         * **Real world:** computing perimeters/boundary lengths of regions in raster data — GIS land-cover maps,
         * image segmentation masks (shape descriptors like compactness = 4π·area/perimeter²), cellular automata
         * and game tile maps (wall/coastline rendering decides per tile from its 4 neighbours, exactly this
         * local rule). There grids are huge and often bit-packed, so the transition-counting variant with
         * `popcount(row xor (row shl 1))` is the production form.
         */
        fun islandPerimeter(grid: Array<IntArray>): Int {
            fun gridVal(row: Int, col: Int) = grid.getOrNull(row)?.getOrNull(col)
            fun doIfOne(row: Int, col: Int, fn: () -> Unit) = (gridVal(row, col) == 1).onTrue { fn() }

            return AtomicInt(0).let { acc ->
                grid.forEachIndexed { row, r ->
                    r.forEachIndexed { col, _ ->
                        doIfOne(row, col) {
                            val _ = acc.addAndFetch(4)
                            doIfOne(row + 1, col) { val _ = acc.addAndFetch(-1) }
                            doIfOne(row - 1, col) { val _ = acc.addAndFetch(-1) }
                            doIfOne(row, col + 1) { val _ = acc.addAndFetch(-1) }
                            doIfOne(row, col - 1) { val _ = acc.addAndFetch(-1) }
                        }
                    }
                }
                acc.load()
            }
        }

        /**
         * ## Reference (lt-ref) — grid edge counting (land cells minus shared edges)
         *
         * **Restatement:** a 0/1 grid contains exactly one 4-connected island of 1s. Each cell is a unit square.
         * Return the length of the island's outline — the number of unit edges that separate a land cell from water
         * or from the outside of the grid.
         *
         * **Pattern:** *local contribution per cell* on a grid. Instead of walking around the boundary (a global,
         * fiddly traversal), express the answer as a sum of quantities each cell can compute from its immediate
         * neighbours. It fits because the perimeter is literally a count of edges, and every edge belongs to at most
         * two cells.
         *
         * ### Intuition
         * An isolated land cell has perimeter 4. Glue two land cells together along one edge: that edge disappears
         * from *both* squares' outlines, so the total drops by 2. Hence
         * `perimeter = 4 · (land cells) − 2 · (shared land–land edges)`. To count every shared edge exactly once,
         * each land cell only looks **right** and **down** — the left and up edges were already counted by the
         * neighbour that looked right/down at it.
         *
         * ### Core concepts
         * - **Edge-based counting** — reduce a geometric quantity (length, area) to counting discrete grid edges;
         *   here, perimeter = number of land/non-land edges.
         * - **Double counting / canonical direction** — a pairwise relation seen from both endpoints is counted
         *   twice; fixing one direction (right/down only) counts each pair once. The same trick appears in counting
         *   grid adjacencies, undirected graph edges, and handshake-style sums.
         * - **4-connectivity** — only horizontal/vertical neighbours share an edge; diagonal neighbours touch at a
         *   point and never affect the perimeter.
         * - **Implicit border = water** — cells outside the grid behave as water; with right/down-only checks, a
         *   bound check on `r + 1 < rows` / `c + 1 < cols` is all that is needed.
         *
         * ### Approach
         * 1. Initialise `land = 0`, `shared = 0`.
         * 2. Scan every cell `(r, c)`. Skip water.
         * 3. For a land cell: `land++`; if the cell below exists and is land, `shared++`; if the cell to the right
         *    exists and is land, `shared++`.
         * 4. Return `4 * land - 2 * shared`.
         *
         * ### Complexity
         * O(R·C) time / O(1) space.
         * - Time: one pass over the grid, constant work (two neighbour probes) per cell; every cell must be read at
         *   least once to find the island, so this is optimal.
         * - Space: two counters; no visited set, no recursion stack.
         *
         * ### Common pitfalls
         * - **Checking all four directions and still subtracting 2** — that counts each shared edge twice; either
         *   look in all four and subtract 1 per land neighbour, or look in two and subtract 2.
         * - **Out-of-bounds access** on the last row/column — the grid edge is perimeter, not an error.
         * - **Reaching for DFS/BFS** — it works (add 1 per step into water/out of bounds) but needs a visited
         *   marker and up to R·C = 10⁴ recursion depth; no traversal is needed since every land cell is on the
         *   single island anyway.
         * - **Counting diagonal neighbours** — they share no edge.
         * - **Relying on "no lakes"** is unnecessary: edge counting would also count lake shores, which is the
         *   natural definition of perimeter; the guarantee just keeps the answer unambiguous.
         */
        fun referenceSolution(grid: Array<IntArray>): Int {
            val rows = grid.size
            val cols = grid[0].size
            var land = 0
            var shared = 0
            for (r in 0 until rows) {
                for (c in 0 until cols) {
                    if (grid[r][c] != 1) continue
                    land++
                    if (r + 1 < rows && grid[r + 1][c] == 1) shared++
                    if (c + 1 < cols && grid[r][c + 1] == 1) shared++
                }
            }
            return 4 * land - 2 * shared
        }

    }
}
