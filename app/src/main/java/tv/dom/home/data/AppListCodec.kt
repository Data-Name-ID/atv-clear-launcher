package tv.dom.home.data

/** Сохранённый список приложений: по нему рисуется первый кадр, пока система отвечает на настоящий запрос. */
object AppListCodec {
    private const val FIELDS = 7
    private val file = LineFile("dom-apps 1")

    fun encode(apps: List<AppEntry>): String = file.wrap(apps.map { a ->
        listOf(a.pkg, a.activity, oneLine(a.label), a.updated, a.installed, a.system, a.color).joinToString("\t")
    })

    /** Название без переносов и табуляций: только таким оно вернётся из файла. */
    fun oneLine(label: String) = label.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ')

    /** Пустой список, если файл повреждён: его тут же заменит свежий запрос. */
    fun decode(text: String): List<AppEntry> {
        val lines = file.unwrap(text) ?: return emptyList()
        return try {
            lines.map { line ->
                val f = line.split('\t')
                require(f.size == FIELDS)
                AppEntry(f[0], f[1], f[2], f[3].toLong(), f[4].toLong(), f[5].toBooleanStrict(), f[6].toInt())
            }
        } catch (_: IllegalArgumentException) {
            emptyList()
        }
    }
}
