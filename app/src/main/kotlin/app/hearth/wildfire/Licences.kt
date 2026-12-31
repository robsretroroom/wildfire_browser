package app.hearth.wildfire

import android.content.Context
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.unit.dp
import app.hearth.wildfire.firelight.*
import app.hearth.wildfire.firelight.wildfire.LocalFire

/** A line that is only drawn, with dashes or equals signs. */
internal fun isRule(line: String) = line.trim().let { t -> t.length >= 5 && t.all { it == '-' || it == '=' } }

/**
 * Every part Wildfire contains, with its owner and the full text of its licence: Wildfire first, then what it is based on, then the rest.
 * [read] gives a file of the repo, which the build copies into the app. A new part of the app needs a row here and a line in NOTICE.md.
 */
internal fun licences(read: (String) -> String): List<FireLicence> {
    // the kit joins the lines of a paragraph and knows a title by its deep indent, so the indents stay. A line that is only drawn becomes an empty one
    fun text(file: String) = read(file).lines().joinToString("\n") { if (isRule(it)) "" else it.trimEnd() }.trim('\n')
    val gpl = text("LICENSE")
    val apache = text("Apache-2.0.txt")
    return listOf(
        FireLicence("Wildfire", "GPL 3.0", FireAboutWords.COPYRIGHT, gpl),
        FireLicence("GeckoView", "Mozilla Public License 2.0", "Mozilla Foundation and contributors. Used unchanged. Source code: github.com/mozilla-firefox/firefox", text("MPL-2.0.txt")),
        FireLicence("uBlock Origin", "GPL 3.0", "Raymond Hill and contributors. Used unchanged. Source code: github.com/gorhill/uBlock", gpl),
        FireLicence("AndroidX and Jetpack Compose", "Apache License 2.0", "The Android Open Source Project", apache),
        FireLicence("Kotlin and kotlinx", "Apache License 2.0", "JetBrains s.r.o. and contributors", apache),
        FireLicence("Guava", "Apache License 2.0", "The Guava Authors", apache),
        FireLicence("SnakeYAML", "Apache License 2.0", "Copyright (c) 2008, SnakeYAML", apache),
        FireLicence("JSpecify", "Apache License 2.0", "The JSpecify Authors", apache),
        FireLicence("Google Play services", "Android SDK License", "Google LLC. Firefox\u2019s engine brings it along, for signing in with security keys. It is not free software.", text("Android-SDK-License.txt")),
        FireLicence("Fraunces", "SIL Open Font License 1.1", "Copyright 2020 The Fraunces Project Authors", text("FRAUNCES-OFL.txt")),
        FireLicence("Bluetooth icon from Lucide", "ISC License", "Cole Bemis and Lucide Contributors", text("ISC-Lucide.txt")),
    )
}

internal fun licences(ctx: Context): List<FireLicence> = licences { name -> ctx.assets.open(name).bufferedReader().use { it.readText() } }

@Composable
internal fun LicencesDialog(a: MainActivity, d: Dlg.Licences) {
    val list = remember { licences(a) }
    LicencesPage(list, d.open, { d.open = it }, rememberTrap(d), { a.dialogScroll = it }) { a.closeDialog() }
}

/**
 * The kit's page of licences over the whole screen. Beside the list stands the text of the row with the focus, which L1 and R1 scroll. On a narrow
 * screen the list stands alone: A opens a text ([open], -1 for none) on a page of its own, where the D-pad scrolls too. [onScroller] gets what scrolls.
 */
@Composable
internal fun LicencesPage(
    list: List<FireLicence>, open: Int, onOpen: (Int) -> Unit, trap: Modifier, onScroller: (((Int) -> Unit)?) -> Unit,
    phoneStatus: @Composable () -> Unit = { PhoneStatus() }, status: @Composable () -> Unit = { StatusBar() }, onClose: () -> Unit,
) {
    val fire = LocalFire.current
    val anim = LocalAnim.current
    val compact = LocalCompact.current
    val touch = compact && !LocalController.current
    val side = if (compact) 16.dp else 28.dp
    // as in Settings: the strip beside the camera only held upright, else the time and battery in the header
    val strip = heldUpright()
    val right: @Composable () -> Unit = { if (!strip) status() }
    val rows = remember { list.map { FocusRequester() } }
    // the licence that had the focus last
    var at by remember { mutableIntStateOf(0) }
    FireBackdrop(fire, trap.solid()) {
        Column(Modifier.fillMaxSize()) {
            if (strip) phoneStatus()
            BoxWithConstraints(Modifier.weight(1f)) {
                val narrow = maxWidth < FIRE_LICENCES_WIDE
                // turned while a text was open: it stands beside the list now
                LaunchedEffect(narrow) { if (!narrow && open >= 0) { at = open; onOpen(-1) } }
                val scroll = remember(at, open) { ScrollState(0) }
                if (narrow && open >= 0) {
                    ScrollBySteps(scroll, 160.dp, onScroller)
                    val first = remember { FocusRequester() }
                    val back = rememberFocusItem(onClose, first)
                    LaunchedEffect(Unit) { first.startHere() }
                    FireLicencePage(
                        list[open], fire, side = side, animate = anim, headerRight = right, hints = if (touch) emptyList() else fireHints(listOf("L1/R1" to "Scroll", "B" to "Back")),
                        textScroll = scroll, onBack = onClose, backFocused = back.focused, backModifier = back.modifier, bar = !touch,
                    )
                } else {
                    if (!narrow) ScrollBySteps(scroll, 160.dp, onScroller)
                    val back = rememberFocusItem(onClose)
                    // a finger on a row shows its text; with the focus there it already stands there
                    val items = list.indices.map { i -> rememberFocusItem({ at = i; if (narrow) onOpen(i) }, rows[i], onFocus = { at = i }, enabled = narrow || at != i) }
                    LaunchedEffect(Unit) { rows[at].startHere() }
                    val hints = listOfNotNull(if (narrow) null else "L1/R1" to "Scroll", if (back.focused) "A" to "Select" else if (narrow) "A" to "Open" else null, "B" to "Back")
                    FireLicences(
                        FireApp.Wildfire, list, at, fire, side = side, animate = anim, headerRight = right, rowModifier = { items[it].modifier }, hints = if (touch) emptyList() else fireHints(hints),
                        textScroll = scroll, onBack = onClose, backFocused = back.focused, backModifier = back.modifier, listFocused = items[at].focused, bar = !touch, narrow = narrow,
                    )
                }
            }
        }
    }
}
