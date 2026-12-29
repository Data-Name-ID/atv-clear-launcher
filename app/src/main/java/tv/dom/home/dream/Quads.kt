package tv.dom.home.dream

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader

/** Много одинаковых картинок разного цвета и размера. Уходят видеоядру одним вызовом, без объектов в кадре. */
class Quads(private val count: Int, sprite: Bitmap, blend: BlendMode = BlendMode.SRC_OVER) {
    private val corners = FloatArray(count * 8)
    private val texture = FloatArray(count * 8)
    private val colors = IntArray(count * 4)
    private val triangles = ShortArray(count * 6)
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG).apply {
        shader = BitmapShader(sprite, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        blendMode = blend
    }

    init {
        val w = sprite.width.toFloat()
        val h = sprite.height.toFloat()
        for (i in 0 until count) {
            rect(texture, i, 0f, 0f, w, h)
            for ((k, corner) in ORDER.withIndex()) triangles[6 * i + k] = (4 * i + corner).toShort()
        }
    }

    fun put(i: Int, left: Float, top: Float, right: Float, bottom: Float, color: Int) {
        rect(corners, i, left, top, right, bottom)
        colors.fill(color, 4 * i, 4 * i + 4)
    }

    fun dot(i: Int, x: Float, y: Float, half: Float, color: Int) = put(i, x - half, y - half, x + half, y + half, color)

    fun draw(canvas: Canvas) {
        if (count == 0) return
        canvas.drawVertices(
            Canvas.VertexMode.TRIANGLES, corners.size, corners, 0, texture, 0, colors, 0,
            triangles, 0, triangles.size, paint,
        )
    }

    private fun rect(to: FloatArray, i: Int, l: Float, t: Float, r: Float, b: Float) {
        val v = 8 * i
        to[v] = l; to[v + 1] = t
        to[v + 2] = r; to[v + 3] = t
        to[v + 4] = r; to[v + 5] = b
        to[v + 6] = l; to[v + 7] = b
    }

    companion object {
        private val ORDER = intArrayOf(0, 1, 2, 0, 2, 3)

        /** Цвет с прозрачностью от 0 до 1. */
        fun alpha(color: Int, a: Float): Int = (color and 0xFFFFFF) or ((a.coerceIn(0f, 1f) * 255).toInt() shl 24)

        /** Маленькая точка с мягким краем: крупная картинка при сильном уменьшении мерцала бы. */
        fun dotSprite(): Bitmap = sprite(8, 8) { drawCircle(4f, 4f, 3.4f, it) }

        fun glowSprite(): Bitmap = sprite(48, 48) {
            it.shader = RadialGradient(24f, 24f, 24f, intArrayOf(-1, 0x59FFFFFF, 0x00FFFFFF), floatArrayOf(0f, 0.35f, 1f), Shader.TileMode.CLAMP)
            drawPaint(it)
        }

        /** Чёрточка с круглыми концами. */
        fun dashSprite(): Bitmap = sprite(32, 6) { drawRoundRect(1f, 1f, 31f, 5f, 2f, 2f, it) }

        fun solidSprite(): Bitmap = sprite(2, 2) { drawPaint(it) }

        private fun sprite(w: Int, h: Int, draw: Canvas.(Paint) -> Unit): Bitmap =
            Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also {
                Canvas(it).draw(Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
            }
    }
}
