package tv.dom.home.data

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.util.DisplayMetrics
import android.util.Log
import tv.dom.home.ui.Ui
import java.io.File
import java.io.IOException

/**
 * Готовые картинки плиток на диске: баннер приложения, а без него иконка с названием.
 * Углы скруглены заранее, чтобы видеоядро не обрезало каждую плитку в каждом кадре. Вызывать в фоне.
 */
class ArtStore(private val context: Context) {
    private val dir = File(context.cacheDir, "art").apply { mkdirs() }
    private val pm: PackageManager = context.packageManager

    private fun file(app: AppEntry, width: Int) =
        File(dir, "${app.pkg}-${app.updated}-${app.label.hashCode()}-$width${Covers.key(app.pkg)}.png")

    fun cached(app: AppEntry, width: Int): Bitmap? {
        val file = file(app, width)
        if (!file.exists()) return null
        val options = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.HARDWARE }
        return BitmapFactory.decodeFile(file.path, options) ?: null.also { file.delete() }
    }

    /**
     * Рисует плитку, отдаёт её с цветом в [onReady] и только потом сохраняет: показ не ждёт записи на диск.
     * Ошибка чужого приложения даёт запасную иконку, а не падение.
     */
    fun render(app: AppEntry, width: Int, height: Int, onReady: (Bitmap, Int) -> Unit) {
        val flat = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(flat)
        canvas.drawColor(Ui.PLATE)
        val banner = attempt(app) { banner(app) }
        val drawn = banner != null && attempt(app) { drawCover(canvas, banner, width, height) } != null
        val color = if (drawn) Colors.vivid(flat) else {
            canvas.drawColor(Ui.PLATE)
            drawIconTile(canvas, app, width, height)
        }
        val rounded = round(flat, Ui.tileRadius)
        flat.recycle()
        // Как и картинка из кэша: в памяти видеоядра, без второй копии у процессора.
        val hardware = rounded.copy(Bitmap.Config.HARDWARE, false)
        onReady(hardware ?: rounded, color)
        save(rounded, file(app, width))
        if (hardware != null) rounded.recycle()
    }

    /** Удаляет картинки, которые больше не относятся ни к одному приложению или размеру. */
    fun trim(apps: List<AppEntry>, width: Int) {
        val keep = apps.mapTo(HashSet()) { file(it, width).name }
        dir.listFiles()?.forEach { if (it.name !in keep) it.delete() }
    }

    private fun banner(app: AppEntry): Drawable? {
        Covers.of(app.pkg)?.let { return context.getDrawable(it) }
        val activity = pm.getActivityInfo(ComponentName(app.pkg, app.activity), PackageManager.ComponentInfoFlags.of(0))
        val id = if (activity.banner != 0) activity.banner else activity.applicationInfo.banner
        if (id == 0) return null
        // Плитка больше стандартного баннера 160x90 dp, поэтому сначала просим картинку крупнее.
        return pm.getResourcesForApplication(activity.applicationInfo)
            .getDrawableForDensity(id, DisplayMetrics.DENSITY_XXXHIGH, null)
    }

    private fun drawCover(canvas: Canvas, d: Drawable, width: Int, height: Int) {
        val iw = d.intrinsicWidth.takeIf { it > 0 } ?: width
        val ih = d.intrinsicHeight.takeIf { it > 0 } ?: height
        val scale = maxOf(width / iw.toFloat(), height / ih.toFloat())
        val w = Math.round(iw * scale)
        val h = Math.round(ih * scale)
        d.isFilterBitmap = true
        d.setBounds((width - w) / 2, (height - h) / 2, (width + w) / 2, (height + h) / 2)
        d.draw(canvas)
    }

    /** Иконка слева, название справа. Возвращает цвет иконки. */
    private fun drawIconTile(canvas: Canvas, app: AppEntry, width: Int, height: Int): Int {
        val size = Math.round(height * 0.42f)
        val pad = Math.round(height * 0.15f)
        val icon = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val drawn = attempt(app) {
            val d = pm.getActivityIcon(ComponentName(app.pkg, app.activity))
            d.setBounds(0, 0, size, size)
            d.draw(Canvas(icon))
        }
        if (drawn == null) {
            icon.eraseColor(0)
            pm.defaultActivityIcon.apply { setBounds(0, 0, size, size) }.draw(Canvas(icon))
        }
        canvas.drawBitmap(icon, pad.toFloat(), (height - size) / 2f, null)
        val left = pad + size + pad * 0.75f
        val text = Ui.textLayout(app.label, height * 0.14f, Ui.semibold, Ui.TEXT, Math.round(width - left - pad * 0.6f), 2)
        canvas.save()
        canvas.translate(left, (height - text.height) / 2f)
        text.draw(canvas)
        canvas.restore()
        return Colors.vivid(icon).also { icon.recycle() }
    }

    private fun round(src: Bitmap, radius: Float): Bitmap {
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = BitmapShader(src, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        Canvas(out).drawRoundRect(0f, 0f, src.width.toFloat(), src.height.toFloat(), radius, radius, paint)
        return out
    }

    /** Через временный файл: оборванная запись не должна остаться в кэше. */
    private fun save(bitmap: Bitmap, target: File) {
        val part = File(dir, target.name + ".part")
        try {
            // При нехватке места compress не бросает исключение, а возвращает false.
            val whole = part.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            if (!whole || !part.renameTo(target)) part.delete()
        } catch (e: IOException) {
            part.delete()
            Log.w("Dom", "Не сохранить картинку", e)
        }
    }

    /** Чужие ресурсы могут бросить что угодно, в том числе OutOfMemoryError на огромной картинке. */
    private fun <T : Any> attempt(app: AppEntry, block: () -> T?): T? = try {
        block()
    } catch (e: Exception) {
        Log.w("Dom", "Картинка ${app.pkg} не читается", e)
        null
    } catch (e: OutOfMemoryError) {
        Log.w("Dom", "Картинка ${app.pkg} слишком велика", e)
        null
    }
}
