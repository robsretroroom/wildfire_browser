package app.hearth.wildfire

import android.content.Context
import app.hearth.wildfire.firelight.FireSound
import app.hearth.wildfire.firelight.FireSounds

/**
 * Wildfire's sounds: Firelight's own ([FireSounds]) for everything you press, on the media volume and as loud as the "Sound volume"
 * setting says.
 */
object Sounds {
    /** How often something answered, heard or not: by it the end of a list is told from a press that did something. */
    var count = 0
        private set
    /** Until then a moving focus is silent: it jumps along with the page, menu or dialog a press opened. */
    private var quietUntil = 0L
    /** While a press is dealt with, what it asked for waits here: one press makes one sound, the one that says most. */
    private var pressing = false
    private var best: FireSound? = null

    /** Only for the tests: every sound that plays. */
    internal var heard: ((FireSound) -> Unit)? = null
    private fun out(s: FireSound) { heard?.invoke(s); FireSounds.play(s) }

    /** From 0 to 1. */
    var volume: Float
        get() = FireSounds.volume
        set(v) { FireSounds.volume = v }

    fun init(ctx: Context) {
        FireSounds.init(ctx)
        // the files of the sounds from before Firelight
        val old = listOf("sounds", "sounds2").map { java.io.File(ctx.cacheDir, it) }
        Thread { old.forEach { f -> runCatching { f.deleteRecursively() } } }.start()
    }

    /** On or off, and how loud: Hearth's "Sound volume" while Wildfire follows Hearth ([hearthVolume]), else Wildfire's own. */
    fun apply(prefs: Prefs) {
        FireSounds.enabled = prefs.sounds
        volume = (hearthVolume(prefs) ?: prefs.soundVolume) / 100f
    }

    /** Hearth's "Sound volume" while Match Hearth is on and Hearth is installed, else null: then Wildfire's own counts. */
    fun hearthVolume(prefs: Prefs): Int? = if (prefs.matchHearth && prefs.hearthVolume >= 0) prefs.hearthVolume else null

    private fun weight(s: FireSound) = when (s) { FireSound.Select, FireSound.Back -> 1; FireSound.Notify -> 3; else -> 5 }

    private fun play(sound: FireSound) {
        count++
        quietUntil = System.currentTimeMillis() + 350
        val b = best
        if (!pressing) out(sound) else if (b == null || weight(sound) >= weight(b)) best = sound
    }

    /** The focus moved to another item. Silent right after a press: then it only jumps along. */
    fun move() { count++; if (!pressing && System.currentTimeMillis() >= quietUntil) out(FireSound.Move) }
    /** One step of a value: [moved] false at its end. */
    fun step(moved: Boolean) { count++; out(if (moved) FireSound.Move else FireSound.Edge) }
    /** The focus can't go further. */
    fun edge() = out(FireSound.Edge)
    /** An item was activated, or a menu, window or dialog opens. */
    fun select() = play(FireSound.Select)
    /** One step back; something is cancelled, removed or hidden. */
    fun back() = play(FireSound.Back)
    /** A screen or menu closes. Inside a press that says something else already (an entry that opens a page) it is silent: A goes up. */
    fun closed() { if (pressing) count++ else back() }
    /** Another tab or page, with L1, R1 or a finger: [changed] false when it is the open one already. */
    fun tab(changed: Boolean = true) { if (changed) play(FireSound.Tab) else { count++; out(FireSound.Edge) } }
    /** The chime, for news: something was found, is finished or did not work. An answer that only explains a press has none. */
    fun notice() = play(FireSound.Notify)

    /** Does what a press does, with one sound for all of it: what says most of what [action] asked for, or else Select. */
    fun press(action: () -> Unit) {
        if (pressing) { action(); return }
        pressing = true
        best = null
        try { action() } finally { pressing = false }
        play(best ?: FireSound.Select)
    }
}
