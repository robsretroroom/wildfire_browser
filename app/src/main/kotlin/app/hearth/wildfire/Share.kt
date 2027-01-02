package app.hearth.wildfire

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.content.res.Configuration
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import app.hearth.wildfire.firelight.*
import app.hearth.wildfire.firelight.wildfire.LocalFire
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import kotlinx.coroutines.flow.first
import kotlin.math.roundToInt

// "Share": the kit's window in place of Android's popup, in which a controller can't choose anything. Here are the apps, the order and the opening.

internal const val SHARE_NONE = "No app can take this. Copy the address instead"
internal const val SHARE_GONE = "This app didn\u2019t open. Choose another one"

/** An app that takes an address. Its icon comes a moment after its name. */
class ShareApp(val at: ComponentName, val name: String) {
    var icon by mutableStateOf<ImageBitmap?>(null)
    /** A light outline, which takes the colour of the words. */
    @Volatile var outline = false
}

object Shares {
    /** One thread of its own: names and icons are read from the other apps' files. */
    internal var io: Executor = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())

    fun intent(text: String): Intent = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)

    /** The apps that take an address and may be opened by others, without Wildfire itself: the one used [last] first, the others by their name. */
    internal fun find(ctx: Context, last: String): List<Pair<ShareApp, ResolveInfo>> {
        val pm = ctx.packageManager
        val by = java.text.Collator.getInstance()
        return pm.queryIntentActivities(intent(""), PackageManager.MATCH_DEFAULT_ONLY).filter { r ->
            val i = r.activityInfo
            i != null && i.exported && i.packageName != ctx.packageName && (i.permission.isNullOrEmpty() || ctx.checkSelfPermission(i.permission) == PackageManager.PERMISSION_GRANTED)
        }.map { r -> ShareApp(ComponentName(r.activityInfo.packageName, r.activityInfo.name), r.loadLabel(pm).toString().trim().ifEmpty { r.activityInfo.packageName }) to r }
            .distinctBy { it.first.at }
            .sortedWith { a, b ->
                val la = a.first.at.flattenToString() == last; val lb = b.first.at.flattenToString() == last
                if (la != lb) (if (la) -1 else 1) else by.compare(a.first.name, b.first.name)
            }
    }

    /** Finds the apps for [d] and then their icons, [px] large, in the shape Android gives them. [give] gets the apps on the main thread. Nothing more is read once the window is gone. */
    fun load(ctx: Context, d: Dlg.Share, last: String, px: Int, give: (List<ShareApp>) -> Unit) {
        val app = ctx.applicationContext
        io.execute {
            val found = runCatching { find(app, last) }.onFailure { android.util.Log.w("Wildfire", "the apps to share with", it) }.getOrDefault(emptyList())
            main.post { give(found.map { it.first }) }
            for ((a, r) in found) {
                if (d.gone) return@execute
                val bmp = runCatching { r.loadIcon(app.packageManager).toBitmap(px, px) }.getOrNull() ?: continue
                a.outline = fireLightOutline(bmp)
                val icon = bmp.asImageBitmap()
                main.post { a.icon = icon }
            }
        }
    }
}

/** What is shared from a private tab leaves no trace: the app isn't kept as the one used last. */
internal fun MainActivity.openShared(d: Dlg.Share, i: Int) {
    val apps = d.apps ?: return
    val app = apps.getOrNull(i)
    if (app == null) {
        dialog = null
        runCatching { startActivity(Intent.createChooser(Shares.intent(d.text), null)) }.onFailure { failed(SHARE_NONE, it) }
        return
    }
    try {
        startActivity(Shares.intent(d.text).setComponent(app.at))
        if (!d.private) prefs.shareLast = app.at.flattenToString()
        dialog = null
    } catch (e: ActivityNotFoundException) {
        // it was removed while the window was open
        d.apps = apps - app
        failed(SHARE_GONE, e)
    } catch (e: Exception) {
        failed(SHARE_GONE, e)
    }
}

/** The dimmed layer is there at once, the window as soon as the apps are known. None at all: a message, and no window. */
@Composable
internal fun ShareDialog(a: MainActivity, bar: Dp, d: Dlg.Share) {
    val ctx = LocalContext.current
    val px = with(LocalDensity.current) { FireShareSpec.ICON.roundToPx() }
    LaunchedEffect(d) {
        if (d.apps == null) Shares.load(ctx, d, a.prefs.shareLast, px) { found ->
            if (a.dialog === d) { if (found.isEmpty()) { a.dialog = null; a.failed(SHARE_NONE) } else d.apps = found }
        }
    }
    DisposableEffect(d) { onDispose { d.gone = true } }
    val trap = rememberTrap(a.dialog)
    val onHints = rememberHintsOf(a)
    val apps = d.apps
    if (apps == null) Box(Modifier.fillMaxSize().padding(bottom = bar).then(trap)) { Dimmed(bar) { a.closeDialog() } }
    else ShareView(d.name, d.detail, if (d.picture) null else Favicons.icons[d.site], if (d.picture) FireIcons.image else FireIcons.globe, apps.map { FireShareApp(it.name, it.icon, it.outline) }, bar, trap, onHints, { a.closeDialog() }) { a.openShared(d, it) }
}

/** The kit moves its tiles itself, so the focused one is always in view: Compose's own scrolling to the focus stays out of it. */
@OptIn(ExperimentalFoundationApi::class)
private val KitScrolls = object : BringIntoViewSpec { override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float) = 0f }

/** The window from its data alone, so the pictures can draw it too. [site]: the icon of the page's site, else [icon]. Behind the [apps] comes "Android's menu", so [onPick] gets one number more. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ShareView(
    name: String, detail: String, site: ImageBitmap?, icon: List<String>, apps: List<FireShareApp>, bar: Dp, trap: Modifier,
    onHints: (List<Pair<String, String>>) -> Unit, onClose: () -> Unit, onPick: (Int) -> Unit,
) {
    val fire = LocalFire.current
    val first = remember { FocusRequester() }
    val scroll = rememberScrollState()
    val all = apps + FireShareApp(FireShareWords.ANDROID, lines = FireIcons.more)
    SideEffect { onHints(WINDOW_HINTS) }
    // the kit counts its tiles by Android's size of the screen; Wildfire draws in units of its own ([ScaleSpec]), so here it gets the size in those
    val own = LocalConfiguration.current
    val k = LocalContext.current.resources.displayMetrics.density / LocalDensity.current.density
    val units = remember(own, k) { Configuration(own).apply { screenWidthDp = (own.screenWidthDp * k).roundToInt(); screenHeightDp = (own.screenHeightDp * k).roundToInt() } }
    Box(Modifier.fillMaxSize().padding(bottom = bar).then(trap)) {
        Dimmed(bar) { onClose() }
        CompositionLocalProvider(LocalConfiguration provides units, LocalBringIntoViewSpec provides KitScrolls) {
            LaunchedEffect(Unit) { first.tryFocus() }
            val items = ArrayList<FocusItem>()
            for (i in all.indices) items += rememberFocusItem({ onPick(i) }, if (i == 0) first else null)
            val columns = rememberFireShareColumns(all.map { it.name })
            // with more rows than fit the window gets a little lower, so that its edge goes through the words of a row, as in every list ([listCut]): only that shows that more follow
            val density = LocalDensity.current
            var card by remember { mutableIntStateOf(0) }
            var tile by remember { mutableIntStateOf(0) }
            var most by remember(units, columns, all.size) { mutableStateOf(Dp.Unspecified) }
            var opened by remember { mutableStateOf(false) }
            LaunchedEffect(units, columns, all.size) {
                if (opened) withFrameNanos {}
                snapshotFlow { tile > 0 && card > 0 && scroll.viewportSize > 0 && scroll.maxValue < Int.MAX_VALUE }.first { it }
                opened = true
                if (scroll.maxValue == 0) return@LaunchedEffect
                val lead = with(density) { FireSpec.GAP.roundToPx() }; val step = tile + with(density) { FireShareSpec.GAP.roundToPx() }
                // a tile ends here with the first line of its name: most names have one, and the room for a second one below it is empty
                val words = with(density) { 81.dp.roundToPx() }.coerceAtMost(tile)
                val high = listCut(scroll.viewportSize, List((all.size + columns - 1) / columns) { r -> RowSpot(lead + r * step, lead + r * step + words, false) }, density)
                if (high < scroll.viewportSize) most = with(density) { (card - (scroll.viewportSize - high)).toDp() }
            }
            FireShareCard(
                FireShareWords.SHARE, name, detail, fire, all, items.indexOfFirst { it.focused }, columns,
                Modifier.align(Alignment.Center).belowTime().heightIn(max = most).onSizeChanged { card = it.height }.solid(), icon = icon,
                picture = if (site == null) null else ({ Image(site, null, Modifier.size(32.dp).clip(RoundedCornerShape(6.dp))) }),
                glass = true, overContent = LocalOverPage.current, animate = LocalAnim.current, scroll = scroll, tileModifier = { i -> if (i == 0) Modifier.onSizeChanged { tile = it.height }.then(items[i].modifier) else items[i].modifier },
            )
        }
    }
}
