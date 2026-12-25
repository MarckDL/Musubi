package musubi.protocol

/** How to turn the TV field into new text: [deletes] backspaces from the end, then type [insert]. */
data class TextEdit(val deletes: Int, val kept: String, val insert: String)

fun textEdit(old: String, new: String): TextEdit {
    var same = old.commonPrefixWith(new).length
    // Never cut an emoji (surrogate pair) in half.
    if (same > 0 && old[same - 1].isHighSurrogate()) same--
    return TextEdit(old.codePointCount(same, old.length), old.substring(0, same), new.substring(same))
}
