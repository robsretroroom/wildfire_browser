package app.hearth.wildfire

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import app.hearth.wildfire.firelight.FireSound
import app.hearth.wildfire.firelight.FireSounds
import java.io.File
import java.io.RandomAccessFile
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sin

/**
 * Wildfire's sounds: Firelight's own ([FireSounds]) for everything you press, on the media volume and as loud as the "Sound volume"
 * setting says. The setup's splash still has its old ones, made here as tiny tones, until it moves to Firelight too.
 */
object Sounds {
    @Volatile var enabled = true
        private set
    private var pool: SoundPool? = null
    private val ids = HashMap<String, Int>()
    private const val RATE = 44100

    /** How many sounds were asked for: [press] sees by it whether a press already made one. */
    private var asked = 0
    /** Until then a moving focus is silent: it jumps along with the page, menu or dialog a press opened. */
    private var quietUntil = 0L

    /** From 0 to 1. */
    var volume: Float
        get() = FireSounds.volume
        set(v) { FireSounds.volume = v }

    fun init(ctx: Context) {
        FireSounds.init(ctx)
        if (pool != null) return
        val sp = SoundPool.Builder()
            .setMaxStreams(3)
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
            .build()
        runCatching {
            val dir = File(ctx.cacheDir, "sounds2").apply { mkdirs() }
            for (name in listOf("move", "crackle", "ignite")) {
                val f = File(dir, "0-$name.wav")
                write(f, render(name))
                ids[name] = sp.load(f.path, 1)
            }
        }
        pool = sp
    }

    /** On or off, and how loud: Hearth's "Sound volume" while Hearth is installed, else Wildfire's own. */
    fun apply(prefs: Prefs) {
        enabled = prefs.sounds
        FireSounds.enabled = prefs.sounds
        volume = (prefs.hearthVolume.takeIf { it >= 0 } ?: prefs.soundVolume) / 100f
    }

    // ---- synthesis: small building blocks, mixed into one short mono clip ----

    private fun lp(x: FloatArray, fc: Double): FloatArray {
        val a = exp(-2 * PI * fc / RATE).toFloat()
        var s = 0f
        for (i in x.indices) { s = (1 - a) * x[i] + a * s; x[i] = s }
        return x
    }

    private fun norm(x: FloatArray, gain: Double): FloatArray {
        var m = 0f
        for (v in x) m = max(m, abs(v))
        if (m > 0f) for (i in x.indices) x[i] = x[i] / m * gain.toFloat()
        return x
    }

    /** A hollow wood knock: three body modes and a very faint crackle, softened. */
    private fun woodTap(f: Double, ms: Int, gain: Double, crackle: Double, rnd: java.util.Random): FloatArray {
        val n = RATE * ms / 1000
        val x = FloatArray(n)
        val dec = 55.0
        for (i in 0 until n) {
            val t = i.toDouble() / RATE
            var v = sin(2 * PI * f * t) * exp(-t * dec) + 0.45 * sin(2 * PI * f * 2.35 * t) * exp(-t * dec * 1.8) + 0.2 * sin(2 * PI * f * 4.1 * t) * exp(-t * dec * 3)
            v += lp1(rnd.nextDouble() * 2 - 1) * exp(-t * 220) * crackle
            x[i] = v.toFloat()
        }
        val k = (0.003 * RATE).toInt().coerceAtLeast(1)
        for (i in 0 until k.coerceAtMost(n)) x[i] *= i.toFloat() / k
        return norm(lp(x, 2600.0), gain)
    }
    private var crackleState = 0.0
    private fun lp1(v: Double): Double { crackleState = 0.55 * crackleState + 0.45 * v; return crackleState }

    /** A warm rounded tone with a slow, soft start. */
    private fun warm(f: Double, ms: Int, gain: Double, dec: Double = 16.0): FloatArray {
        val n = RATE * ms / 1000
        val x = FloatArray(n)
        for (i in 0 until n) {
            val t = i.toDouble() / RATE
            x[i] = ((sin(2 * PI * f * t) + 0.3 * sin(2 * PI * 2 * f * t) + 0.12 * sin(2 * PI * 3 * f * t)) * exp(-t * dec)).toFloat()
        }
        val k = (0.012 * RATE).toInt().coerceAtLeast(1)
        for (i in 0 until k.coerceAtMost(n)) x[i] *= i.toFloat() / k
        return norm(lp(x, 2200.0), gain)
    }

    /** A few tiny ember pops. */
    private fun ember(ms: Int, gain: Double, rnd: java.util.Random): FloatArray {
        val n = RATE * ms / 1000
        val x = FloatArray(n)
        repeat(3) {
            val p = rnd.nextInt(n / 2)
            val len = (0.004 * RATE).toInt()
            for (i in 0 until len) if (p + i < n) x[p + i] += ((rnd.nextDouble() * 2 - 1) * exp(-i / (len / 4.0))).toFloat()
        }
        return norm(lp(x, 3000.0), gain)
    }

    private fun mix(a: FloatArray, b: FloatArray, offsetMs: Int): FloatArray {
        val off = RATE * offsetMs / 1000
        val o = FloatArray(max(a.size, off + b.size))
        for (i in a.indices) o[i] += a[i]
        for (i in b.indices) o[off + i] += b[i]
        return o
    }

    /** The setup splash: a stone is set (a soft knock), embers crackle as the fire is lit, then a warm tone opens up with the flame. */
    private fun render(name: String): FloatArray {
        val rnd = java.util.Random(5)
        return when (name) {
            "crackle" -> ember(380, 0.34, rnd)
            "ignite" -> mix(mix(warm(262.0, 900, 0.30, 3.2), warm(392.0, 1100, 0.24, 2.6), 260), ember(500, 0.16, rnd), 60)
            else -> woodTap(330.0, 60, 0.22, 0.15, rnd)
        }
    }

    private fun write(f: File, samples: FloatArray) {
        val pcm = ByteArray(samples.size * 2)
        for (i in samples.indices) {
            val v = (samples[i] * 32767).toInt().coerceIn(-32768, 32767)
            pcm[2 * i] = (v and 0xFF).toByte(); pcm[2 * i + 1] = ((v shr 8) and 0xFF).toByte()
        }
        RandomAccessFile(f, "rw").use { w ->
            w.setLength(0)
            fun le(x: Int) = byteArrayOf(x.toByte(), (x shr 8).toByte(), (x shr 16).toByte(), (x shr 24).toByte())
            w.writeBytes("RIFF"); w.write(le(36 + pcm.size)); w.writeBytes("WAVEfmt "); w.write(le(16))
            w.write(byteArrayOf(1, 0, 1, 0)); w.write(le(RATE)); w.write(le(RATE * 2)); w.write(byteArrayOf(2, 0, 16, 0))
            w.writeBytes("data"); w.write(le(pcm.size)); w.write(pcm)
        }
    }

    private fun play(name: String) {
        if (enabled) ids[name]?.let { pool?.play(it, 1f, 1f, 1, 0, 1f) }
    }

    private fun play(sound: FireSound) {
        asked++
        quietUntil = System.currentTimeMillis() + 350
        FireSounds.play(sound)
    }

    /** The focus moved to another item. Silent right after a press: then it only jumps along. */
    fun move() { if (System.currentTimeMillis() >= quietUntil) FireSounds.play(FireSound.Move) }
    /** An item was activated. */
    fun select() = play(FireSound.Select)
    /** One step back. */
    fun back() = play(FireSound.Back)
    /** Another tab or page, with L1, R1 or a finger. */
    fun tab() = play(FireSound.Tab)

    /** Does what a press does, with one sound for it: the one [action] makes itself (Back, Tab), or else Select. */
    fun press(action: () -> Unit) {
        val before = asked
        action()
        if (asked == before) select()
    }

    /** The setup splash: a stone is set, the embers crackle, the flame opens. */
    fun stone() = play("move")
    fun crackle() = play("crackle")
    fun ignite() = play("ignite")
}
