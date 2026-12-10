package leetcode.utils.type_converters

import leetcode.utils.TypeConverters
import kotlin.reflect.typeOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@Suppress("UNCHECKED_CAST")
class ListOfStringListsConverterTest {

    @Test
    fun `convert string to List of String lists`() {
        val result =
            TypeConverters.convert("""[["a","b"],["b","c"]]""", typeOf<List<List<String>>>()) as List<List<String>>
        assertEquals(listOf(listOf("a", "b"), listOf("b", "c")), result)
    }

    @Test
    fun `equal List of String lists - string expected`() =
        assertTrue(
            TypeConverters.equal(
                listOf(listOf("a", "b"), listOf("b", "c")),
                """[["a","b"],["b","c"]]""",
                typeOf<List<List<String>>>()
            )
        )

    @Test
    fun `equal List of String lists - typed expected`() =
        assertTrue(
            TypeConverters.equal(
                listOf(listOf("a", "b"), listOf("b", "c")),
                listOf(listOf("a", "b"), listOf("b", "c")),
                typeOf<List<List<String>>>()
            )
        )

    @Test
    fun `row holding an empty string stays distinct from an empty row`() {
        val type = typeOf<List<List<String>>>()
        assertEquals(listOf(listOf("")), TypeConverters.convert("""[[""]]""", type))
        assertEquals(listOf(emptyList<String>()), TypeConverters.convert("""[[]]""", type))
        assertEquals(
            listOf(emptyList(), listOf(""), listOf("", "a")),
            TypeConverters.convert("""[[],[""],["","a"]]""", type)
        )
    }

    @Test
    fun `equal - result with an empty-string row matches its string form, in any order too`() {
        val type = typeOf<List<List<String>>>()
        assertTrue(TypeConverters.equal(listOf(listOf("")), """[[""]]""", type))
        assertTrue(TypeConverters.equal(listOf(listOf("")), """[[""]]""", type, anyOrder = true))
        assertFalse(TypeConverters.equal(listOf(emptyList<String>()), """[[""]]""", type))
    }
}
