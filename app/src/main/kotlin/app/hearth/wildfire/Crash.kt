package app.hearth.wildfire

import android.content.Context
import android.os.Build
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * When Wildfire closes by itself, what went wrong is written to a file inside the app (no addresses, no page content). The
 * next start shows it once, to copy or to report. Nothing is sent anywhere.
 */
object Crash {
    private var installed = false

    private fun file(ctx: Context) = File(ctx.filesDir, "crash.txt")

    fun install(ctx: Context) {
        if (installed) return
        installed = true
        val app = ctx.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, e ->
            runCatching {
                val sw = StringWriter()
                e.printStackTrace(PrintWriter(sw))
                val head = listOf(
                    "Wildfire ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                    "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}), ${Build.MANUFACTURER} ${Build.MODEL}",
                    "Firefox engine ${BuildConfig.GECKO_VERSION}",
                    SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ROOT).format(Date()) + ", thread ${thread.name}",
                )
                file(app).writeText(head.joinToString("\n") + "\n\n" + sw.toString().take(12_000))
            }
            previous?.uncaughtException(thread, e)
        }
    }

    /** The report of the last crash, once: reading it removes it. */
    fun take(ctx: Context): String? {
        val f = file(ctx)
        if (!f.exists()) return null
        val text = runCatching { f.readText() }.getOrNull()
        f.delete()
        return text?.takeIf { it.isNotBlank() }
    }
}
