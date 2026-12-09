import kotlinx.coroutines.coroutineScope

suspend fun main() = coroutineScope {
    println(test())
}


fun test() = 1 in (1..<0)
