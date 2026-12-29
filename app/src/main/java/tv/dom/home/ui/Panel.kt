package tv.dom.home.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Typeface
import android.text.TextUtils
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import tv.dom.home.logic.Dir

/** Страница панели. Строки запрашиваются заново после каждого изменения. */
class Page(val title: String, val subtitle: String = "", val rows: () -> List<Row>) {
    var index = 0
    var key: String? = null
}

/** Панель справа: меню плитки, настройки и списки приложений. Главный экран остаётся виден рядом. */
@SuppressLint("ViewConstructor")
class Panel(context: Context, private val onToggle: (open: Boolean) -> Unit) : LinearLayout(context) {
    private val title = text(19f, Ui.semibold, Ui.TEXT)
    private val subtitle = text(12.5f, Ui.regular, Ui.TEXT_DIM)
    // Список нужен только открытой панели, поэтому первый кадр его не ждёт.
    private val list by lazy(LazyThreadSafetyMode.NONE) { buildList() }
    private val adapter = Rows()
    private val stack = ArrayDeque<Page>()
    private var rows: List<Row> = emptyList()

    val isOpen: Boolean get() = stack.isNotEmpty()

    init {
        orientation = VERTICAL
        visibility = GONE
        setBackgroundColor(BACKGROUND)
        setPadding(Ui.px(20), Ui.px(27), Ui.px(20), 0)
        title.maxLines = 2
        subtitle.maxLines = 4
        subtitle.setLineSpacing(0f, 1.15f)
        addView(title, params(Ui.px(12)))
        addView(subtitle, params(Ui.px(12)).apply { topMargin = Ui.px(6) })
    }

    /** Создаёт список заранее, чтобы первое открытие было без задержки. */
    fun prepare() { list }

    private fun buildList() = RecyclerView(context).also {
        it.layoutManager = LinearLayoutManager(context)
        it.itemAnimator = null
        it.adapter = adapter
        it.isFocusable = false
        it.clipToPadding = false
        it.setPadding(0, 0, 0, Ui.px(27))
        addView(it, LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f).apply { topMargin = Ui.px(16) })
    }

    fun open(page: Page) {
        val wasOpen = isOpen
        stack.addLast(page)
        refresh()
        if (wasOpen) return turnPage(1)
        onToggle(true)
        animate().cancel()
        visibility = VISIBLE
        if (Ui.animations) {
            translationX = WIDTH_DP * Ui.density
            animate().translationX(0f).setDuration(SLIDE_MS).withEndAction(null).start()
        } else translationX = 0f
    }

    /** На предыдущую страницу, а с первой страницы закрывает панель. */
    fun back() {
        if (stack.size <= 1) return close()
        stack.removeLast()
        refresh()
        turnPage(-1)
    }

    /** Следующая страница въезжает справа, предыдущая слева. */
    private fun turnPage(from: Int) {
        if (!Ui.animations) return
        for (v in listOf(title, subtitle, list)) {
            v.alpha = 0f
            v.translationX = from * Ui.px(28).toFloat()
            v.animate().alpha(1f).translationX(0f).setDuration(SLIDE_MS).start()
        }
    }

    fun close() {
        if (!isOpen) return
        stack.clear()
        onToggle(false)
        animate().cancel()
        if (Ui.animations) animate().translationX(WIDTH_DP * Ui.density).setDuration(SLIDE_MS).withEndAction { visibility = GONE }.start()
        else visibility = GONE
    }

    @SuppressLint("NotifyDataSetChanged") // строк немного, а меняться могут все сразу
    fun refresh() {
        val page = stack.lastOrNull() ?: return
        rows = page.rows()
        if (rows.isEmpty()) return close()
        val same = rows.indexOfFirst { it.key == page.key }
        page.index = if (same >= 0) same else page.index.coerceIn(rows.indices)
        page.key = rows[page.index].key
        title.text = page.title
        subtitle.text = page.subtitle
        subtitle.visibility = if (page.subtitle.isEmpty()) GONE else VISIBLE
        adapter.notifyDataSetChanged()
        reveal(page.index)
    }

    /** [held] значит, что стрелку удерживают: это листает строки, но не щёлкает переключателем туда и обратно. */
    fun move(dir: Dir, held: Boolean) {
        val page = stack.lastOrNull() ?: return
        when (dir) {
            Dir.UP -> select(page, page.index - 1)
            Dir.DOWN -> select(page, page.index + 1)
            Dir.LEFT -> if (!held) rows.getOrNull(page.index)?.onSide?.invoke(-1)
            Dir.RIGHT -> if (!held) rows.getOrNull(page.index)?.onSide?.invoke(1)
        }
    }

    fun click() {
        val page = stack.lastOrNull() ?: return
        rows.getOrNull(page.index)?.onClick?.invoke()
    }

    private fun select(page: Page, to: Int) {
        if (to !in rows.indices) return
        val from = page.index
        page.index = to
        page.key = rows[to].key
        adapter.notifyItemChanged(from)
        adapter.notifyItemChanged(to)
        reveal(to)
    }

    /** Выбранная строка держится ближе к середине, чтобы были видны соседние. */
    private fun reveal(index: Int) =
        (list.layoutManager as LinearLayoutManager).scrollToPositionWithOffset(index, Ui.px(170))

    private inner class Rows : RecyclerView.Adapter<RowHolder>() {
        override fun getItemCount() = rows.size
        override fun onCreateViewHolder(parent: ViewGroup, type: Int) = RowHolder(RowView(context))
        override fun onBindViewHolder(holder: RowHolder, position: Int) =
            holder.view.bind(rows[position], position == stack.lastOrNull()?.index)
    }

    private class RowHolder(val view: RowView) : RecyclerView.ViewHolder(view)

    private fun params(side: Int) = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
        marginStart = side
        marginEnd = side
    }

    private fun text(sizeDp: Float, font: Typeface, color: Int) =
        Ui.label(context, sizeDp, font, color).apply { ellipsize = TextUtils.TruncateAt.END }

    companion object {
        const val WIDTH_DP = 360
        const val SLIDE_MS = 180L
        private const val BACKGROUND = 0xFF12141A.toInt()
    }
}
