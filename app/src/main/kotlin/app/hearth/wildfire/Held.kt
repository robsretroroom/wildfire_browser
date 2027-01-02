package app.hearth.wildfire

/**
 * One direction of a D-pad that reports itself as a hat: -1, 0 or 1. Wildfire repeats a held one itself, so it has to know when
 * it is let go. It may never hear of it: Ember, once open, takes the D-pad for itself, also the release of a press that began
 * before. So [end] ends a press from this side.
 */
class HeldDirection {
    /** What counts as held now. */
    var now = 0
        private set
    /** Ended from this side while maybe still held: this value counts for nothing until the D-pad reports another one. */
    private var skip = 0

    /** The D-pad reports [raw]. True when what counts as held has changed. */
    fun read(raw: Int): Boolean {
        val v = if (skip != 0 && raw == skip) 0 else { skip = 0; raw }
        if (v == now) return false
        now = v
        return true
    }

    /** Nothing is held any more. A press that was still on does not start again by itself; one ended earlier is forgotten. */
    fun end() { skip = now; now = 0 }

    /** The next report counts whatever it is: whoever had the D-pad meanwhile may have kept the release. */
    fun fresh() { skip = 0 }
}
