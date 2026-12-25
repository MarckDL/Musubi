package musubi.app

import kotlin.math.roundToInt

/** [saved] order first; names it does not list keep their place at the end. */
fun arrange(all: List<String>, saved: List<String>): List<String> =
    saved.filter { it in all }.distinct().let { known -> known + (all - known.toSet()) }

fun move(list: List<String>, item: String, delta: Int): List<String> {
    val from = list.indexOf(item)
    val to = (from + delta).coerceIn(list.indices)
    return list.toMutableList().apply { add(to, removeAt(from)) }
}

/** How many places a row dragged [offset] pixels from where it sits has to move. */
fun dragSteps(offset: Float, rowHeight: Int, index: Int, count: Int): Int =
    if (rowHeight <= 0) 0 else (offset / rowHeight).roundToInt().coerceIn(-index, count - 1 - index)
