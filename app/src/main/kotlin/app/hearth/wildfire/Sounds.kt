package app.hearth.wildfire

import android.content.Context
import app.hearth.wildfire.firelight.FireSound
import app.hearth.wildfire.firelight.FireSounds

/**
 * Wildfire's sounds: Firelight's own ([FireSounds]) for everything you press, on the media volume and as loud as the "Sound volume"
 * setting says.
 */
object Sounds {
    /** How many sounds were asked for: [press] sees by it whether a press already made one. */
    private var asked = 0
    /** Until then a moving focus is silent: it jumps along with the page, menu or dialog a press opened. */
    private var quietUntil = 0L

    /** From 0 to 1. */
    var volume: Float
        get() = FireSounds.volume
        set(v) { FireSounds.volume = v }

    fun init(ctx: Context) = FireSounds.init(ctx)

    /** On or off, and how loud: Hearth's "Sound volume" while Hearth is installed, else Wildfire's own. */
    fun apply(prefs: Prefs) {
        FireSounds.enabled = prefs.sounds
        volume = (prefs.hearthVolume.takeIf { it >= 0 } ?: prefs.soundVolume) / 100f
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
}
