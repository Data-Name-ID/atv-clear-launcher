package tv.dom.home.data

/** Текстовый вид файла: заголовок с версией, строки и `end`. Без последней строки файл считается оборванным. */
internal class LineFile(private val header: String) {
    fun wrap(lines: List<String>): String = (listOf(header) + lines + END).joinToString("\n", postfix = "\n")

    /** null, если файл повреждён. */
    fun unwrap(text: String): List<String>? {
        val lines = text.lines().filter { it.isNotEmpty() }
        if (lines.size < 2 || lines.first() != header || lines.last() != END) return null
        return lines.subList(1, lines.size - 1)
    }

    private companion object {
        const val END = "end"
    }
}
