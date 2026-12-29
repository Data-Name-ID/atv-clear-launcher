package tv.dom.home.logic

import java.time.LocalDateTime
import java.time.ZoneOffset
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

/** Цвета неба, солнце и луна в нужную минуту. Доли по ширине экрана от 0 до 1. */
class Sky(
    /** Высота солнца над горизонтом в градусах, ночью отрицательная. */
    val sun: Float,
    val sunX: Float,
    val moonX: Float,
    /** 0 у горизонта, 1 в середине ночи. */
    val moonHeight: Float,
    val moonAlpha: Float,
    /** Доля лунного месяца: 0 новолуние, 0.5 полнолуние. */
    val moonPhase: Float,
    val top: Int,
    val middle: Int,
    /** Дымка у горизонта. */
    val haze: Int,
    /** Самое близкое и тёмное. */
    val near: Int,
    val stars: Float,
    val hour: Float,
    val snow: Boolean,
) {
    /** Цвет предмета в дымке: 0 у горизонта, 1 совсем рядом. */
    fun atDepth(depth: Float): Int =
        mix(mix(haze, middle, (depth * 1.9f).coerceAtMost(1f) * 0.85f), near, Math.pow(depth.toDouble(), 1.25).toFloat())

    private class Stop(val sun: Float, val top: Int, val middle: Int, val haze: Int, val near: Int, val stars: Float)

    companion object {
        // Места стика приложение не знает и не спрашивает: широта Москвы, полдень в 12:30.
        private const val LATITUDE = 55.75 * PI / 180
        private const val TILT = 23.44 * PI / 180
        private const val NOON = 12.5
        private const val MOON_MONTH = 29.530588
        /** Новолуние 6 января 2000, в днях от 1970 года. */
        private const val NEW_MOON = 10962.76

        private val STOPS = listOf(
            Stop(-14f, 0x050B1C, 0x0F2145, 0x2C4B72, 0x04070E, 1f),
            Stop(-7f, 0x0C1636, 0x2A3566, 0x8A6A86, 0x070A14, 0.6f),
            Stop(-1f, 0x1B2A56, 0x6A5680, 0xF0936A, 0x0D0E18, 0.1f),
            Stop(5f, 0x2F4F80, 0x8C93A8, 0xF5C28E, 0x141A22, 0f),
            Stop(14f, 0x3A6EA5, 0x7FAFCF, 0xCFE0E6, 0x16262B, 0f),
        )

        /** Ночь без луны для северного сияния. */
        val POLAR = Sky(
            -90f, 0f, 0f, 0f, 0f, 0f, opaque(0x030818), opaque(0x071A36), opaque(0x12405A), opaque(0x02060C),
            1f, 0f, false,
        )

        fun at(time: LocalDateTime): Sky {
            val hour = time.hour + time.minute / 60.0
            val decline = -TILT * cos(2 * PI * (time.dayOfYear + 10) / 365)
            val sun = (asin(
                sin(LATITUDE) * sin(decline) + cos(LATITUDE) * cos(decline) * cos((hour - NOON) * PI / 12)
            ) * 180 / PI).toFloat()
            val half = acos(-tan(LATITUDE) * tan(decline)) * 12 / PI
            val day = (hour - NOON + half) / (2 * half)
            val night = ((hour - NOON - half + 24) % 24) / (24 - 2 * half)

            val i = STOPS.indexOfFirst { sun <= it.sun }.let { if (it < 0) STOPS.lastIndex else it }.coerceAtLeast(1)
            val a = STOPS[i - 1]
            val b = STOPS[i]
            val k = ((sun - a.sun) / (b.sun - a.sun)).coerceIn(0f, 1f)
            // Часовой пояс для фазы не важен: ошибка в несколько часов на глаз не видна.
            val days = time.toEpochSecond(ZoneOffset.UTC) / 86400.0 - NEW_MOON
            return Sky(
                sun = sun,
                sunX = (0.14 + 0.72 * day).toFloat(),
                moonX = (0.2 + 0.66 * night).toFloat(),
                moonHeight = sin(PI * night.coerceIn(0.0, 1.0)).toFloat(),
                moonAlpha = ((-sun - 1) / 6).coerceIn(0f, 1f),
                moonPhase = (days.mod(MOON_MONTH) / MOON_MONTH).toFloat(),
                top = mix(a.top, b.top, k),
                middle = mix(a.middle, b.middle, k),
                haze = mix(a.haze, b.haze, k),
                near = mix(a.near, b.near, k),
                stars = a.stars + (b.stars - a.stars) * k,
                hour = hour.toFloat(),
                snow = time.monthValue !in 4..10,
            )
        }

        fun opaque(rgb: Int) = rgb or (0xFF shl 24)

        /** Непрозрачная смесь двух цветов. */
        fun mix(a: Int, b: Int, k: Float): Int {
            fun part(shift: Int): Int {
                val from = a shr shift and 0xFF
                val to = b shr shift and 0xFF
                return Math.round(from + (to - from) * k) shl shift
            }
            return opaque(part(16) or part(8) or part(0))
        }
    }
}
