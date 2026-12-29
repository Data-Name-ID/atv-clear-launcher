package tv.dom.home.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Rect
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import tv.dom.home.R
import tv.dom.home.data.AppEntry
import tv.dom.home.data.Colors
import tv.dom.home.logic.Arrangement
import tv.dom.home.logic.Dir
import tv.dom.home.logic.GridNav
import tv.dom.home.logic.Pos
import tv.dom.home.logic.Section
import tv.dom.home.logic.SpringValue

/**
 * Главный экран. Позиция фокуса хранится здесь, а не ищется системой по соседству, поэтому потеряться
 * или перескочить она не может. Страница и ряд избранного прокручиваются сдвигом, без новой раскладки.
 */
@SuppressLint("ViewConstructor")
class Board(context: Context, private val requestArt: (AppEntry, Int, Int) -> Unit) : FrameLayout(context) {
    private val glow = GlowView(context)
    private val page = layer()
    /** Всё, что меняется вместе со вкладкой. Шапка и рамка не листаются. */
    private val body = layer()
    private val strip = layer()
    private val past = PastPage(context)
    private val favLabel = label(R.string.favorites)
    private val allLabel = label(R.string.section_apps)
    private val name = Ui.line(context, 14f, Ui.semibold, Ui.TEXT).apply {
        gravity = Gravity.CENTER_HORIZONTAL
        ellipsize = TextUtils.TruncateAt.END
    }
    private val frame = FrameView(context)
    private val add = AddView(context)
    private val mark = checkNotNull(context.getDrawable(R.drawable.ic_home))
    private val tiles = HashMap<String, TileView>()
    private val motion = TileMotion()
    private val scroll = Spring { page.translationY = it }
    private val favScroll = Spring { strip.translationX = it }
    /** Вкладки стоят рядом, как страницы: главная слева, все приложения справа. Здесь место экрана над ними. */
    private val flip = Spring(SpringValue.PAGE, ::onFlip)

    val top = TopBar(context, ::onTopMoved)
    /** Открытая вкладка. */
    var tab = Tab.MAIN
        private set
    var arrangement = Arrangement(emptyList(), emptyList())
        private set
    private var pos = Pos(Section.FAV, 0)
    var favFirst = 0
        private set
    private var metrics = Metrics(4, true)
    private var lastColumn = 0
    private var scaled: View? = null
    private var hasAdd = false
    private var covered = 0
    private var shift = 0f
    private var launching: TileView? = null
    private var scrollTarget = 0
    private var touched = false
    /** Пока страницы листаются, рамка едет на своё новое место, а не прыгает: она одна на обе. */
    private val flipping get() = past.visibility == VISIBLE

    init {
        clipChildren = false
        forceHasOverlappingRendering(false)
        addView(glow, LayoutParams(GlowView.WIDTH, GlowView.HEIGHT))
        addView(page, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        page.addView(past, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        page.addView(body, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        page.addView(top, LayoutParams(Ui.px(864), Ui.px(32)).apply { leftMargin = Ui.px(48); topMargin = Ui.px(27) })
        body.addView(favLabel, wrap())
        body.addView(allLabel, wrap())
        body.addView(strip, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        body.addView(name, LayoutParams(metrics.tileW * 2, LayoutParams.WRAP_CONTENT))
        page.addView(frame, LayoutParams(Ui.px(260), Ui.px(160)))
        name.outlineProvider = null
        name.translationZ = 2f
        frame.translationZ = 2f
        // Плитка, которая въезжает в избранное, едет над сеткой.
        strip.translationZ = 0.5f
    }

    val nav: GridNav
        get() = GridNav(top.buttons.size, arrangement.fav.size, gridCount, metrics.columns, favFirst)

    private val gridCount get() = arrangement.grid.size + if (hasAdd) 1 else 0

    /** Пакет плитки в фокусе, null на кнопках шапки. */
    val focusedPkg: String?
        get() = when (pos.section) {
            Section.TOP -> null
            Section.FAV -> arrangement.fav.getOrNull(pos.index)
            Section.GRID -> arrangement.grid.getOrNull(pos.index)
        }

    val addFocused: Boolean get() = hasAdd && pos == Pos(Section.GRID, arrangement.grid.size)

    val focusedButton: TopButton? get() = if (pos.section == Section.TOP) top.buttons.getOrNull(pos.index) else null

    fun setGlow(on: Boolean) {
        glow.visibility = if (on) VISIBLE else GONE
        // До первого кадра маску не считаем: её подготовит [prepareGlow].
        if (isAttachedToWindow) glow.prepare()
    }

    fun prepareGlow() = glow.prepare()

    fun setMoving(moving: Boolean) = frame.setMoving(moving)

    /**
     * Перелистывает на другую вкладку. Её плитки можно выбирать сразу, не дожидаясь конца движения.
     * true, если вкладка сменилась: после этого нужен [show].
     */
    fun showTab(next: Tab): Boolean {
        if (next == tab) return false
        // До первого показа листать нечего: вкладка восстановлена после выгрузки из памяти.
        val animate = Ui.animations && isLaidOut
        if (animate) leavePage()
        tab = next
        flip.to(pageX(next), animate)
        top.showTab(next)
        allLabel.setText(if (next == Tab.MAIN) R.string.section_apps else R.string.by_name)
        return true
    }

    /** Прежняя страница остаётся на экране снимком. Новая начинается сверху, поэтому прокрутка сбрасывается. */
    private fun leavePage() {
        val y = scroll.value
        past.take(body, y)
        // Соседние плитки избранного стоят за краем экрана, на другую страницу они заходить не должны.
        body.clipBounds = Rect(0, 0, screenW(), Int.MAX_VALUE / 2)
        scroll.to(0f, false)
        frame.shift(y)
        if (y == 0f) return
        // Шапка была прокручена вместе со страницей и возвращается сверху.
        top.translationY = maxOf(y, -Ui.px(64).toFloat())
        top.animate().translationY(0f).setDuration(TOP_MS).start()
    }

    private fun onFlip(x: Float) {
        body.translationX = pageX(tab) - x
        // Вкладок две, значит снимок это всегда другая из них.
        past.translationX = pageX(if (tab == Tab.MAIN) Tab.ALL else Tab.MAIN) - x
        if (body.translationX != 0f) return
        past.clear()
        body.clipBounds = null
    }

    private fun pageX(tab: Tab) = (tab.ordinal * screenW()).toFloat()

    /**
     * Показывает новую расстановку. Фокус остаётся на том же приложении, даже если оно сменило место,
     * а если приложения больше нет, переходит на ближайшую плитку.
     */
    fun show(
        next: Arrangement, apps: Map<String, AppEntry>, columns: Int, focusPkg: String?, slide: Boolean,
        /** В конце сетки стоит плитка «Добавить». */
        withAdd: Boolean = false,
        /** Приложения с меткой «на главном». */
        marked: Set<String> = emptySet(),
    ) {
        val stayOnAdd = withAdd && addFocused
        hasAdd = withAdd
        // При первом показе и смене размера плитки сразу стоят на местах.
        val animate = slide && Ui.animations && columns == metrics.columns && tiles.isNotEmpty()
        if (!animate) motion.finishLeaving()
        arrangement = next
        metrics = Metrics(columns, next.fav.isNotEmpty())
        if (name.layoutParams.width != metrics.tileW * 2) name.layoutParams = LayoutParams(metrics.tileW * 2, LayoutParams.WRAP_CONTENT)
        val all = next.fav + next.grid
        val gone = tiles.keys - all.toSet()
        for (pkg in gone) tiles.remove(pkg)?.let {
            if (it === scaled) scaled = null
            if (animate) motion.leave(it) else motion.remove(it)
        }
        for (pkg in all) {
            val app = apps[pkg] ?: continue
            val tile = tiles[pkg]?.also { it.bind(app) } ?: TileView(context, app, mark).also { tiles[pkg] = it }
            tile.setMarked(pkg in marked, animate)
        }
        next.fav.forEachIndexed { i, pkg -> place(tiles[pkg], strip, metrics.favBox(i), animate) }
        next.grid.forEachIndexed { i, pkg -> place(tiles[pkg], body, metrics.gridBox(i), animate) }
        placeAdd(animate)
        if (animate && favLabel.visibility == GONE && next.fav.isNotEmpty()) motion.appear(favLabel)
        favLabel.visibility = if (next.fav.isEmpty()) GONE else VISIBLE
        allLabel.visibility = if (gridCount == 0) GONE else VISIBLE
        favLabel.translationX = metrics.left.toFloat()
        favLabel.translationY = metrics.firstLabel.toFloat()
        motion.put(allLabel, metrics.left, metrics.gridLabel, animate)
        val kept = if (stayOnAdd) Pos(Section.GRID, next.grid.size) else focusPkg?.let(next::find)
        // До первого нажатия фокус стоит на главной плитке, даже если приложения появились позже экрана.
        focus(kept ?: if (touched) nav.clamp(pos) else nav.home(), animate)
    }

    /** Кнопка VPN появляется и исчезает вместе с Happ, фокус в шапке остаётся на своей кнопке. */
    fun setHappInstalled(installed: Boolean) {
        val button = focusedButton
        top.setHappInstalled(installed)
        if (button != null) pos = nav.clamp(Pos(Section.TOP, top.buttons.indexOf(button)))
    }

    fun move(dir: Dir) {
        touched = true
        val next = nav.move(pos, dir, top.buttons.indexOf(tab.button), lastColumn)
        if (next != pos) focus(next, Ui.animations)
    }

    fun focus(to: Pos, animate: Boolean) {
        pos = to
        if (to.section != Section.TOP) lastColumn = nav.column(to)
        val shown = if (to.section == Section.FAV) to.index else favFirst
        favFirst = GridNav.favWindow(favFirst, shown, arrangement.fav.size, metrics.columns)
        scrollTarget = if (to.section == Section.GRID) metrics.scrollFor(to.index, gridCount, screenH()) else 0
        scroll.to(-scrollTarget.toFloat(), animate)
        favScroll.to(-favShift().toFloat(), animate)
        loadVisibleArt()
        uncover(animate)
        val tile = focusedPkg?.let(tiles::get)
        val target = tile ?: add.takeIf { addFocused }
        scale(target, animate)
        if (target != null) {
            showFocusedTile(target, tile?.app?.label ?: context.getString(R.string.add_app), tile?.app?.color ?: 0, animate)
        } else {
            name.visibility = INVISIBLE
            focusedButton?.let { showFocusedButton(it, animate) }
        }
    }

    fun setArt(pkg: String, bitmap: Bitmap, color: Int) {
        tiles[pkg]?.setArt(bitmap, color)
        if (pkg == focusedPkg) moveGlow(focusedBox(), color, Ui.animations)
    }

    /** Плитка показывает, что приложение запускается и чего ждёт. */
    fun showLaunch(pkg: String, note: String) {
        hideLaunch()
        launching = tiles[pkg]?.also { it.badge = LaunchBadge(context.getString(R.string.launching), note) }
    }

    /** Ждать больше нечего, приложение уже открывается. */
    fun clearLaunchNote() {
        launching?.badge?.note = ""
        launching?.invalidate()
    }

    fun hideLaunch() {
        launching?.badge = null
        launching = null
    }

    private fun favShift() = favFirst * (metrics.tileW + metrics.gap)

    private fun focusedBox(): Rect = when (pos.section) {
        Section.FAV -> metrics.favBox(pos.index).apply { offset(-favShift(), 0) }
        Section.GRID -> metrics.gridBox(pos.index)
        Section.TOP -> focusedButton?.let(top::box) ?: Rect()
    }

    /** Панель закрывает справа [width] точек, экран рядом с ней темнеет. Плитка в фокусе должна остаться видна рядом с ней. */
    fun setCovered(width: Int) {
        covered = width
        val dim = if (width > 0) DIM else 1f
        // Прозрачность плиток вместо тёмного слоя поверх: видеочип не закрашивает экран второй раз.
        animate().alpha(dim).setDuration(if (Ui.animations) Panel.SLIDE_MS else 0).start()
        uncover(Ui.animations)
    }

    private fun uncover(animate: Boolean) {
        val right = if (covered == 0 || pos.section == Section.TOP) 0 else focusedBox().right + Ui.px(30)
        val to = minOf(0, screenW() - covered - right).toFloat()
        // Перерисовка плиток посреди сдвига его не обрывает.
        if (to == shift) return
        shift = to
        animate().translationX(to).setDuration(if (animate) Panel.SLIDE_MS else 0).start()
    }

    private fun placeAdd(animate: Boolean) {
        val stood = add.visibility == VISIBLE && add.parent != null
        add.visibility = if (hasAdd) VISIBLE else GONE
        if (!hasAdd) return
        val box = metrics.gridBox(arrangement.grid.size)
        if (add.parent == null) body.addView(add, LayoutParams(box.width(), box.height()))
        else if (add.layoutParams.width != box.width()) add.layoutParams = LayoutParams(box.width(), box.height())
        motion.put(add, box.left, box.top, animate && stood)
    }

    private fun showFocusedTile(tile: View, label: String, color: Int, animate: Boolean) {
        val box = focusedBox()
        val grow = Math.round(metrics.tileH * (SCALE - 1) / 2)
        val growX = Math.round(metrics.tileW * (SCALE - 1) / 2)
        val grown = Rect(box.left - growX, box.top - grow, box.right + growX, box.bottom + grow)
        frame.moveTo(grown, Ui.tileRadius * SCALE, Ui.px(4), animate || flipping)
        val x = (box.centerX() - metrics.tileW).toFloat()
        val y = (box.bottom + Ui.px(12)).toFloat()
        // Название мигает, только если оно на новом месте, а не при каждой перерисовке экрана.
        val same = name.visibility == VISIBLE && name.text.toString() == label && name.translationX == x && name.translationY == y
        name.text = label
        name.translationX = x
        name.translationY = y
        name.visibility = VISIBLE
        if (animate && !same) {
            name.alpha = 0f
            name.animate().alpha(1f).setDuration(NAME_MS).start()
        } else if (!animate) {
            name.animate().cancel()
            name.alpha = 1f
        }
        moveGlow(box, color, animate)
        tile.requestFocus()
    }

    private fun showFocusedButton(button: TopButton, animate: Boolean) {
        val box = top.box(button)
        frame.moveTo(box, box.height() / 2f, Ui.px(3), animate || flipping)
        moveGlow(box, Colors.NEUTRAL, animate)
        top.view(button).requestFocus()
    }

    /** Ширина кнопок зависит от текста: рамка подстраивается, когда он сменился. */
    private fun onTopMoved() {
        focusedButton?.let { showFocusedButton(it, false) }
    }

    private fun moveGlow(box: Rect, color: Int, animate: Boolean) =
        glow.moveTo(box.centerX(), box.centerY() - scrollTarget, if (color == 0) Colors.NEUTRAL else color, animate || flipping)

    private fun scale(tile: View?, animate: Boolean) {
        val old = scaled
        if (old !== tile) old?.let { it.translationZ = 0f; scaleTo(it, 1f, animate) }
        tile?.let { it.translationZ = 1f; scaleTo(it, SCALE, animate) }
        scaled = tile
    }

    private fun scaleTo(tile: View, value: Float, animate: Boolean) {
        if (animate) tile.animate().scaleX(value).scaleY(value).setDuration(SCALE_MS).start()
        else {
            tile.animate().cancel()
            tile.scaleX = value
            tile.scaleY = value
        }
    }

    private fun place(tile: TileView?, parent: FrameLayout, box: Rect, animate: Boolean) {
        if (tile == null) return
        val old = tile.parent as FrameLayout?
        if (old !== parent) {
            old?.let {
                // Плитка перешла между избранным и сеткой: на экране она должна остаться там же.
                it.removeView(tile)
                motion.shift(tile, if (it === strip) strip.translationX else -strip.translationX)
            }
            parent.addView(tile, LayoutParams(box.width(), box.height()))
        } else if (tile.layoutParams.width != box.width()) {
            tile.layoutParams = LayoutParams(box.width(), box.height())
        }
        tile.animate().cancel()
        // Могли оборваться появление и уменьшение прежней плитки.
        tile.alpha = 1f
        if (tile !== scaled) { tile.scaleX = 1f; tile.scaleY = 1f }
        motion.put(tile, box.left, box.top, animate && old != null)
        if (animate && old == null) motion.appear(tile)
    }

    /** Картинки держатся в памяти только для видимых рядов и ещё одного экрана вокруг. */
    private fun loadVisibleArt() {
        val screen = screenH()
        arrangement.fav.forEachIndexed { i, pkg ->
            tiles[pkg]?.let { artFor(it, i in favFirst - metrics.columns..favFirst + 2 * metrics.columns) }
        }
        arrangement.grid.forEachIndexed { i, pkg ->
            val y = metrics.gridBox(i).top - scrollTarget
            tiles[pkg]?.let { artFor(it, y in -screen..2 * screen) }
        }
    }

    private fun artFor(tile: TileView, near: Boolean) {
        if (!near) tile.dropArt()
        else if (tile.artWidth != metrics.tileW) {
            // Если сменился размер плитки, старая картинка растягивается, пока не готова новая.
            tile.artWidth = metrics.tileW
            requestArt(tile.app, metrics.tileW, metrics.tileH)
        }
    }

    val tileWidth: Int get() = metrics.tileW

    private fun screenW() = resources.displayMetrics.widthPixels
    private fun screenH() = resources.displayMetrics.heightPixels
    private fun layer() = FrameLayout(context).apply { clipChildren = false; clipToPadding = false }
    private fun wrap() = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT)
    private fun label(id: Int) = Ui.line(context, 15f, Ui.medium, Ui.TEXT_DIM).apply { setText(id) }

    private companion object {
        const val SCALE = 1.04f
        const val DIM = 0.5f
        const val TOP_MS = 260L
        const val SCALE_MS = 140L
        const val NAME_MS = 160L
    }
}
