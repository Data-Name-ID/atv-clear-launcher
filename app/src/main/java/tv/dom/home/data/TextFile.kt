package tv.dom.home.data

import android.util.AtomicFile
import android.util.Log
import java.io.File
import java.io.IOException

/** Файл, который либо записан целиком, либо остался прежним. */
class TextFile(file: File) {
    private val atomic = AtomicFile(file)

    fun read(): String? = try {
        atomic.readFully().toString(Charsets.UTF_8)
    } catch (_: IOException) {
        null
    }

    fun write(text: String) {
        val out = try {
            atomic.startWrite()
        } catch (e: IOException) {
            Log.w("Dom", "Не открыть файл для записи", e)
            return
        }
        try {
            out.write(text.toByteArray(Charsets.UTF_8))
            atomic.finishWrite(out)
        } catch (e: IOException) {
            atomic.failWrite(out)
            Log.w("Dom", "Не записать файл", e)
        }
    }
}
