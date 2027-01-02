package app.hearth.wildfire

import androidx.compose.ui.geometry.Rect

/** Whether something is drawn at [part] of a picture, beside the window [card]; null when the window covers all of it. Without a word there the ground is even. */
internal fun drawnAt(img: java.awt.image.BufferedImage, part: Rect, card: Rect?): Boolean? {
    val not = card?.inflate(3f)
    var least = 765; var most = 0; var seen = 0
    for (y in part.top.toInt().coerceAtLeast(0) until part.bottom.toInt().coerceAtMost(img.height)) for (x in part.left.toInt().coerceAtLeast(0) until part.right.toInt().coerceAtMost(img.width)) {
        if (not != null && not.contains(androidx.compose.ui.geometry.Offset(x + 0.5f, y + 0.5f))) continue
        val c = img.getRGB(x, y); val sum = (c shr 16 and 255) + (c shr 8 and 255) + (c and 255)
        least = minOf(least, sum); most = maxOf(most, sum); seen++
    }
    return if (seen < 40) null else most - least > 60
}
