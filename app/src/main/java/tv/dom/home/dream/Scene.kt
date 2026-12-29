package tv.dom.home.dream

import android.graphics.Canvas
import tv.dom.home.logic.Sky
import java.util.Random

/** Одна картина заставки. Создаётся в фоне: очертания гор и леса считаются заметное время. */
interface Scene {
    /** Раз в минуту: новые цвета и место солнца или луны. */
    fun tint(sky: Sky)

    /** [time] в секундах. */
    fun draw(canvas: Canvas, time: Double)

    /** Часы справа, если слева их перекроет что-то яркое. */
    val clockOnRight: Boolean get() = false

    companion object {
        const val WIDTH = 1920
        const val HEIGHT = 1080

        val ALL: List<() -> Scene> = listOf(::MountainScene, ::CityScene, ::SeaScene, ::AuroraScene)
        private var last = -1

        /** Случайная картина, но не та, что была в прошлый раз. */
        fun next(): () -> Scene {
            last = pick(ALL.size, last, Random())
            return ALL[last]
        }

        fun pick(count: Int, last: Int, random: Random): Int =
            if (last !in 0 until count) random.nextInt(count) else (last + 1 + random.nextInt(count - 1)) % count
    }
}
