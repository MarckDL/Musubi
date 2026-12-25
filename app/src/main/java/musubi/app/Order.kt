package musubi.app

/** [saved] order first; names it does not list keep their place at the end. */
fun arrange(all: List<String>, saved: List<String>): List<String> =
    saved.filter { it in all }.distinct().let { known -> known + (all - known.toSet()) }

fun move(list: List<String>, item: String, delta: Int): List<String> {
    val from = list.indexOf(item)
    val to = (from + delta).coerceIn(list.indices)
    return list.toMutableList().apply { add(to, removeAt(from)) }
}
