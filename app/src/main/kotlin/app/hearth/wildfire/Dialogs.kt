package app.hearth.wildfire

import android.text.format.DateUtils
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** What opens over everything else, as Hearth's dialogs. B or a touch beside it closes it. */
sealed class Dlg {
    class Pick(val title: String, val options: List<String>, val selected: Int, val onPick: (Int) -> Unit) : Dlg()
    class Confirm(
        val title: String, val message: String, val yes: String, val no: String = "Cancel", val danger: Boolean = false,
        val onNo: () -> Unit = {}, val onYes: () -> Unit,
    ) : Dlg()
    object Licences : Dlg()
    object Address : Dlg()
    object Bookmarks : Dlg()
    object History : Dlg()
    object Downloads : Dlg()
    /** Waits for the button that should confirm, as in Hearth. */
    object LearnConfirm : Dlg()
    class Prompt(val tab: Tab, val prompt: PagePrompt) : Dlg()
    /** A line of text to type, such as a folder's name. */
    class TextEntry(val title: String, val value: String, val ok: String = "OK", val onDone: (String) -> Unit) : Dlg()
    object Passwords : Dlg()
    /** What went wrong the last time Wildfire closed by itself. */
    class Crash(val report: String) : Dlg()
}

@Composable
fun DTitle(text: String) = T(text, Modifier.padding(bottom = 10.dp), 22, weight = FontWeight.SemiBold, maxLines = 2)

/** Hearth's dialog box: a dark layer, a rounded box in the middle, the focus inside. */
@Composable
fun DialogBox(a: MainActivity, maxWidth: Dp = 440.dp, top: Boolean = false, content: @Composable () -> Unit) {
    val p = LocalPal.current
    // as in Hearth: the dialog takes the controller until it really has it, and the D-pad cannot leave it
    val trap = rememberTrap(a.dialog)
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f)).tap { a.closeDialog() },
        contentAlignment = if (top) Alignment.TopCenter else Alignment.Center,
    ) {
        Box(
            Modifier.padding(vertical = if (top) 24.dp else 12.dp).fillMaxWidth(0.94f).widthIn(max = maxWidth)
                .lift(24.dp, RoundedCornerShape(20.dp)).clip(RoundedCornerShape(20.dp)).background(p.surface).solid().then(trap).padding(20.dp),
        ) { content() }
    }
}

@Composable
fun DialogHost(a: MainActivity) {
    when (val d = a.dialog) {
        null -> {}
        is Dlg.Pick -> PickDialog(a, d.title, d.options, d.selected) { i -> a.dialog = null; d.onPick(i) }
        is Dlg.Confirm -> ConfirmDialog(a, d)
        is Dlg.Licences -> LicencesDialog(a)
        is Dlg.Address -> AddressDialog(a)
        is Dlg.Bookmarks -> BookmarksDialog(a)
        is Dlg.History -> HistoryDialog(a)
        is Dlg.Downloads -> DownloadsDialog(a)
        is Dlg.LearnConfirm -> LearnConfirmDialog(a)
        is Dlg.Prompt -> PromptDialog(a, d.prompt)
        is Dlg.TextEntry -> TextEntryDialog(a, d)
        is Dlg.Passwords -> PasswordsDialog(a)
        is Dlg.Crash -> CrashDialog(a, d)
    }
}

/** A list to choose one from, with a tick on the current choice. */
@Composable
fun PickDialog(a: MainActivity, title: String, options: List<String>, selected: Int, onPick: (Int) -> Unit) {
    val first = remember { FocusRequester() }
    LaunchedEffect(title) { first.tryFocus() }
    DialogBox(a) {
        Column {
            DTitle(title)
            Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()).padding(vertical = 6.dp)) {
                options.forEachIndexed { i, o ->
                    SettingRow(o, value = if (i == selected) "✓" else null, focusRequester = if (i == selected.coerceAtLeast(0)) first else null) { onPick(i) }
                }
            }
        }
    }
}

@Composable
private fun ConfirmDialog(a: MainActivity, d: Dlg.Confirm) {
    val first = remember(d) { FocusRequester() }
    LaunchedEffect(d) { first.tryFocus() }
    DialogBox(a) {
        Column {
            DTitle(d.title)
            if (d.message.isNotEmpty()) SubLabel(d.message, Modifier.heightIn(max = 260.dp).verticalScroll(rememberScrollState()), 16)
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HButton({ a.closeDialog() }, label = d.no, focusRequester = first)
                HButton({ a.dialog = null; d.onYes() }, label = d.yes, kind = if (d.danger) Kind.Danger else Kind.Primary)
            }
        }
    }
}

// ---- address bar ----

/** "Go to": Hearth's text dialog, with what was visited and what the search engine suggests under it. */
@Composable
private fun AddressDialog(a: MainActivity) {
    val p = LocalPal.current
    val t = a.browser.tab
    val start = if (t == null || t.isStart) "" else t.url
    var value by remember { mutableStateOf(TextFieldValue(start, TextRange(0, start.length))) }
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) { focus.tryFocus(); keyboard?.show() }
    var suggestions by remember { mutableStateOf<List<String>>(emptyList()) }
    val typed = value.text
    val private = t?.private == true
    LaunchedEffect(typed) {
        if (typed == start || typed.isBlank() || private || !a.prefs.suggestions || typed.contains("://")) { suggestions = emptyList(); return@LaunchedEffect }
        delay(180)
        Suggest.get(a.prefs, typed) { suggestions = it }
    }
    val visits = if (typed == start || private) emptyList() else History.matches(typed)
    DialogBox(a, top = true) {
        Column {
            DTitle("Go to")
            Box(Modifier.fillMaxWidth().lift(2.dp, RoundedCornerShape(10.dp)).clip(RoundedCornerShape(10.dp)).background(p.surface2).padding(12.dp)) {
                if (typed.isEmpty()) {
                    T("Search with ${searchNames.getOrElse(a.prefs.search) { searchNames[0] }} or type an address", size = 16, color = p.sub, maxLines = 1)
                }
                BasicTextField(
                    value, { value = it },
                    Modifier.fillMaxWidth().focusRequester(focus),
                    textStyle = TextStyle(color = p.text, fontSize = 16.sp),
                    singleLine = true,
                    cursorBrush = SolidColor(p.accent),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go, autoCorrectEnabled = false),
                    keyboardActions = KeyboardActions(onGo = { a.go(value.text) }),
                )
            }
            Column(Modifier.heightIn(max = 300.dp).verticalScroll(rememberScrollState()).padding(vertical = 6.dp)) {
                visits.forEach { v ->
                    SuggestRow(Icons.history, v.title.ifBlank { host(v.url) }, v.url) { a.go(v.url) }
                }
                suggestions.filter { it != typed }.forEach { s ->
                    SuggestRow(Icons.search, s, null) { a.go(s) }
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HButton({ a.closeDialog() }, label = "Cancel")
                HButton({ a.go(value.text) }, label = "Go", kind = Kind.Primary)
            }
        }
    }
}

@Composable
private fun SuggestRow(icon: List<String>, title: String, sub: String?, onClick: () -> Unit) {
    val p = LocalPal.current
    FocusBox(onClick, Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            SvgIcon(icon, size = 18.dp, color = p.sub)
            Column(Modifier.padding(start = 12.dp)) {
                T(title, size = 15, maxLines = 1)
                if (sub != null) T(sub, size = 12, color = p.sub, maxLines = 1)
            }
        }
    }
}

// ---- lists ----

/** A site's own icon, or its first letter on a colour when it has none. */
@Composable
fun SiteIcon(host: String, label: String, size: Dp, tint: Color) {
    val icon = if (host.isEmpty()) null else favicon(host)
    Box(Modifier.size(size).clip(RoundedCornerShape(size * 0.28f)).background(if (icon != null) Color.White else tint), contentAlignment = Alignment.Center) {
        if (icon != null) Image(icon, null, Modifier.size(size * 0.8f).clip(RoundedCornerShape(size * 0.18f)))
        else T(label.take(1).uppercase(), size = (size.value * 0.46f).toInt().coerceAtLeast(10), color = Color(0xFF1B1409), weight = FontWeight.Bold)
    }
}

/** A row of a list dialog: the row opens, the round X beside it removes, and X on the controller removes the focused one. */
@Composable
fun RemovableRow(
    title: String, sub: String, onOpen: () -> Unit, onRemove: () -> Unit,
    focusRequester: FocusRequester? = null, onHold: (() -> Unit)? = null, leading: @Composable () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FocusBox(onOpen, Modifier.weight(1f).heightIn(min = 52.dp), focusRequester = focusRequester, onFocus = { MainActivity.removeFocused = onRemove }, onLongClick = onHold ?: onRemove) {
            Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                leading()
                Column(Modifier.padding(start = 12.dp)) {
                    T(title, size = 16, weight = FontWeight.Medium, maxLines = 1)
                    SubLabel(sub, maxLines = 1)
                }
            }
        }
        HButton(onRemove, icon = Icons.close, onFocus = { MainActivity.removeFocused = onRemove })
    }
}

@Composable
private fun HistoryDialog(a: MainActivity) {
    val list = History.items
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { first.tryFocus() }
    DialogBox(a, maxWidth = 560.dp) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { DTitle("History") }
                if (list.isNotEmpty()) HButton({
                    a.dialog = Dlg.Confirm("Clear history?", "Every visited page is removed from this list.", "Clear", danger = true, onNo = { a.dialog = Dlg.History }) {
                        History.clear(); a.toast("History cleared")
                    }
                }, label = "Clear", kind = Kind.Danger)
            }
            if (list.isEmpty()) SubLabel("Pages you visit in normal tabs show up here. Private tabs leave no history.", size = 15)
            LazyColumn(Modifier.heightIn(max = 420.dp), contentPadding = PaddingValues(vertical = 6.dp)) {
                itemsIndexed(list, key = { _, v -> v.url + v.time }) { i, v ->
                    val ago = DateUtils.getRelativeTimeSpanString(v.time, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS).toString()
                    RemovableRow(v.title.ifBlank { host(v.url) }, "${host(v.url)} · $ago", { a.openUrl(v.url) }, { History.remove(v) }, if (i == 0) first else null) {
                        SiteIcon(host(v.url), v.title.ifBlank { host(v.url) }, 28.dp, tileColor(i))
                    }
                }
            }
        }
    }
}

@Composable
private fun DownloadsDialog(a: MainActivity) {
    val p = LocalPal.current
    val list = Downloads.items
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { first.tryFocus() }
    DialogBox(a, maxWidth = 560.dp) {
        Column {
            DTitle("Downloads")
            if (list.isEmpty()) SubLabel("Files you download show up here, and in Android's Download folder.", size = 15)
            LazyColumn(Modifier.heightIn(max = 420.dp), contentPadding = PaddingValues(vertical = 6.dp)) {
                itemsIndexed(list) { i, d ->
                    val sub = when (d.state) {
                        DState.RUNNING -> if (d.total > 0) "${sizeText(d.done)} of ${sizeText(d.total)}" else "${sizeText(d.done)} so far"
                        DState.DONE -> listOf(sizeText(d.total), "Tap to open").filter { it.isNotEmpty() }.joinToString(" · ")
                        DState.FAILED -> "Failed"
                    }
                    RemovableRow(d.name, sub, { if (d.state == DState.DONE && !Downloads.open(a, d)) a.toast("No app can open this file") }, { Downloads.remove(a.prefs, d) }, if (i == 0) first else null) {
                        Box(Modifier.size(28.dp).clip(RoundedCornerShape(8.dp)).background(p.btn), contentAlignment = Alignment.Center) {
                            SvgIcon(Icons.download, size = 18.dp, color = if (d.state == DState.FAILED) Danger else p.accent)
                        }
                    }
                    if (d.state == DState.RUNNING && d.total > 0) {
                        Box(Modifier.padding(start = 14.dp, end = 62.dp, bottom = 6.dp).fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(p.line)) {
                            Box(Modifier.fillMaxWidth((d.done.toFloat() / d.total).coerceIn(0f, 1f)).height(4.dp).background(p.accent))
                        }
                    }
                }
            }
        }
    }
}

// ---- what pages ask ----

@Composable
private fun PromptDialog(a: MainActivity, prompt: PagePrompt) {
    val p = LocalPal.current
    val first = remember(prompt) { FocusRequester() }
    LaunchedEffect(prompt) { first.tryFocus() }
    DialogBox(a) {
        Column {
            if (prompt.title.isNotBlank()) DTitle(prompt.title)
            when (prompt) {
                is PagePrompt.Message -> {
                    SubLabel(prompt.text, Modifier.heightIn(max = 260.dp).verticalScroll(rememberScrollState()), 16)
                    Spacer(Modifier.height(18.dp))
                    HButton({ a.answerPrompt(null) }, label = "OK", kind = Kind.Primary, focusRequester = first)
                }
                is PagePrompt.Question -> {
                    SubLabel(prompt.text, Modifier.heightIn(max = 260.dp).verticalScroll(rememberScrollState()), 16)
                    Spacer(Modifier.height(18.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HButton({ a.answerPrompt(false) }, label = "Cancel", focusRequester = first)
                        HButton({ a.answerPrompt(true) }, label = "OK", kind = Kind.Primary)
                    }
                }
                is PagePrompt.TextInput -> {
                    var value by remember { mutableStateOf(TextFieldValue(prompt.value, TextRange(0, prompt.value.length))) }
                    if (prompt.text.isNotBlank()) SubLabel(prompt.text, Modifier.padding(bottom = 10.dp), 16)
                    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(p.surface2).padding(12.dp)) {
                        BasicTextField(
                            value, { value = it }, Modifier.fillMaxWidth().focusRequester(first),
                            textStyle = TextStyle(color = p.text, fontSize = 16.sp), singleLine = true, cursorBrush = SolidColor(p.accent),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { a.answerPrompt(value.text) }),
                        )
                    }
                    Spacer(Modifier.height(18.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HButton({ a.answerPrompt(null) }, label = "Cancel")
                        HButton({ a.answerPrompt(value.text) }, label = "OK", kind = Kind.Primary)
                    }
                }
                is PagePrompt.Choice -> {
                    val sel = prompt.options.indexOfFirst { it.selected && it.enabled }.let { if (it < 0) prompt.options.indexOfFirst { o -> o.enabled } else it }
                    Column(Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState()).padding(vertical = 6.dp)) {
                        prompt.options.forEachIndexed { i, o ->
                            if (o.heading) SectionTitle(o.label)
                            else SettingRow(o.label, value = if (o.selected) "✓" else null, enabled = o.enabled, focusRequester = if (i == sel) first else null) { a.answerPrompt(o) }
                        }
                    }
                }
            }
        }
    }
}

// ---- licences ----

/** The notices, then Wildfire's licence, then the MPL of Firefox's engine. The build copies all three from the repo into the app. */
private fun licenceTexts(ctx: android.content.Context): List<String> {
    fun read(name: String) = runCatching { ctx.assets.open(name).bufferedReader().use { it.readText() }.trimEnd() }.getOrDefault("")
    return licenceParagraphs(read("NOTICE.md") + "\n\n\n\n" + read("LICENSE") + "\n\n\n\n" + read("MPL-2.0.txt"))
}

/** Hearth's long-text dialog: only the text scrolls, Close keeps the focus. Up and down scroll, B closes. */
@Composable
private fun LicencesDialog(a: MainActivity) {
    val p = LocalPal.current
    val texts = remember { licenceTexts(a) }
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val step = with(LocalDensity.current) { 120.dp.toPx() }
    val close = remember { FocusRequester() }
    val compact = LocalCompact.current
    LaunchedEffect(Unit) { close.tryFocus() }
    DisposableEffect(step) {
        a.dialogScroll = { dir -> scope.launch { list.animateScrollBy(dir * step) } }
        onDispose { a.dialogScroll = null }
    }
    DialogBox(a, maxWidth = 640.dp) {
        Column(Modifier.fillMaxHeight(0.9f)) {
            DTitle("Licences")
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), list, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                items(texts) { T(it, Modifier.fillMaxWidth(), if (compact) 12 else 13, p.sub, lineHeight = if (compact) 16 else 17) }
            }
            Spacer(Modifier.height(16.dp))
            HButton({ a.closeDialog() }, label = "Close", kind = Kind.Primary, focusRequester = close)
        }
    }
}

@Composable
private fun LearnConfirmDialog(a: MainActivity) {
    val cancel = remember { FocusRequester() }
    LaunchedEffect(Unit) { cancel.tryFocus() }
    DialogBox(a) {
        Column {
            DTitle("Press the confirm button")
            SubLabel(
                "Press the button on your controller that should confirm, the one labeled A on the controller. Wildfire sets the layout from what the controller reports. Close this window to cancel.",
                size = 16,
            )
            Spacer(Modifier.height(18.dp))
            HButton({ a.closeDialog() }, label = "Cancel", focusRequester = cancel)
        }
    }
}

@Composable
private fun TextEntryDialog(a: MainActivity, d: Dlg.TextEntry) {
    val p = LocalPal.current
    val first = remember(d) { FocusRequester() }
    LaunchedEffect(d) { first.tryFocus() }
    var value by remember(d) { mutableStateOf(TextFieldValue(d.value, TextRange(0, d.value.length))) }
    fun done() { val v = value.text.trim(); if (v.isNotEmpty()) { a.dialog = null; d.onDone(v) } }
    DialogBox(a) {
        Column {
            DTitle(d.title)
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(p.surface2).padding(12.dp)) {
                BasicTextField(
                    value, { value = it }, Modifier.fillMaxWidth().focusRequester(first),
                    textStyle = TextStyle(color = p.text, fontSize = 16.sp), singleLine = true, cursorBrush = SolidColor(p.accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { done() }),
                )
            }
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HButton({ a.closeDialog() }, label = "Cancel")
                HButton({ done() }, label = d.ok, kind = Kind.Primary)
            }
        }
    }
}

/** The saved sign-ins: the row copies the password, X or the round X removes it. */
@Composable
private fun PasswordsDialog(a: MainActivity) {
    val list = Passwords.items
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { first.tryFocus() }
    DialogBox(a, maxWidth = 560.dp) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { DTitle("Passwords") }
                if (list.isNotEmpty()) HButton({
                    a.dialog = Dlg.Confirm("Remove every password?", "Wildfire forgets all ${list.size} saved sign-ins.", "Remove all", danger = true, onNo = { a.dialog = Dlg.Passwords }) {
                        Passwords.clear(); a.toast("Passwords removed")
                    }
                }, label = "Remove all", kind = Kind.Danger)
            }
            if (list.isEmpty()) SubLabel("After you sign in on a site, Wildfire offers to keep the password. Saved ones show up here.", size = 15)
            else SubLabel("Press one to copy its password. They are kept encrypted on this device only.", Modifier.padding(bottom = 6.dp), 14)
            LazyColumn(Modifier.heightIn(max = 400.dp), contentPadding = PaddingValues(vertical = 6.dp)) {
                itemsIndexed(list.sortedBy { it.host }, key = { _, l -> l.guid }) { i, l ->
                    RemovableRow(l.host, l.username.ifEmpty { "(no name)" }, {
                        val cm = a.getSystemService(android.content.ClipboardManager::class.java)
                        val clip = android.content.ClipData.newPlainText("Password", l.password)
                        if (android.os.Build.VERSION.SDK_INT >= 24) clip.description.extras = android.os.PersistableBundle().apply { putBoolean("android.content.extra.IS_SENSITIVE", true) }
                        cm?.setPrimaryClip(clip)
                        a.toast("Password for ${l.host} copied")
                    }, { Passwords.remove(l) }, if (i == 0) first else null) {
                        SiteIcon(l.host, l.host, 28.dp, tileColor(i))
                    }
                }
            }
        }
    }
}

/** Shown once after Wildfire closed by itself: what happened, to copy or to report. */
@Composable
private fun CrashDialog(a: MainActivity, d: Dlg.Crash) {
    val p = LocalPal.current
    val first = remember(d) { FocusRequester() }
    LaunchedEffect(d) { first.tryFocus() }
    DialogBox(a, maxWidth = 640.dp) {
        Column {
            DTitle("Wildfire closed unexpectedly")
            SubLabel("This is what went wrong. Copying it into a report on GitHub helps to fix it. Your pages are not in it.", Modifier.padding(bottom = 10.dp), 15)
            Box(Modifier.fillMaxWidth().heightIn(max = 240.dp).clip(RoundedCornerShape(10.dp)).background(p.surface2).verticalScroll(rememberScrollState()).padding(12.dp)) {
                T(d.report, size = 12, color = p.sub)
            }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HButton({ a.closeDialog() }, label = "Close", focusRequester = first)
                HButton({
                    a.getSystemService(android.content.ClipboardManager::class.java)?.setPrimaryClip(android.content.ClipData.newPlainText("Wildfire crash", d.report))
                    a.toast("Copied")
                }, label = "Copy")
                HButton({
                    a.getSystemService(android.content.ClipboardManager::class.java)?.setPrimaryClip(android.content.ClipData.newPlainText("Wildfire crash", d.report))
                    a.dialog = null
                    a.openUrlInNewTab("https://github.com/robsretroroom/wildfire_browser/issues/new?title=" + android.net.Uri.encode("Crash in " + BuildConfig.VERSION_NAME))
                    a.toast("The report is copied: paste it into the issue")
                }, label = "Report", kind = Kind.Primary)
            }
        }
    }
}
