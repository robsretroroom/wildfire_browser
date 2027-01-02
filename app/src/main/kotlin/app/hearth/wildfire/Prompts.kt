package app.hearth.wildfire

import androidx.compose.runtime.mutableStateListOf
import org.mozilla.geckoview.Autocomplete
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSession.PromptDelegate
import org.mozilla.geckoview.GeckoSession.PromptDelegate.PromptResponse

/** Something a page asks: a message, a yes or no, or a choice from a list (a <select>), of one entry or of several. Shown over the page, run by controller and touch. */
sealed class PagePrompt {
    abstract val title: String

    class Message(override val title: String, val text: String, val done: () -> Unit) : PagePrompt()
    class Question(override val title: String, val text: String, val answer: (Boolean) -> Unit) : PagePrompt()
    class Choice(override val title: String, val options: List<Option>, val pick: (Option?) -> Unit) : PagePrompt()

    /** A list where several entries can be selected. What is selected is kept here, so the window and the Start button say the same. */
    class Several(override val title: String, val options: List<Option>, val done: (List<Option>?) -> Unit) : PagePrompt() {
        private val on = mutableStateListOf<Boolean>().apply { options.forEach { add(it.selected) } }

        fun isOn(i: Int) = on[i]

        /** Selects an entry or takes that back. A heading or a greyed entry stays as it is. */
        fun turn(i: Int) { if (options[i].enabled && !options[i].heading) on[i] = !on[i] }

        /** Everything the page gets, also what it selected itself and greyed: left out, it would be lost. */
        fun selected() = options.filterIndexed { i, o -> on[i] && !o.heading }
    }

    class TextInput(override val title: String, val text: String, val value: String, val answer: (String?) -> Unit) : PagePrompt()

    class Option(val label: String, val selected: Boolean, val enabled: Boolean, val heading: Boolean, internal val raw: PromptDelegate.ChoicePrompt.Choice?)
}

/** Turns the page's questions into PagePrompts. Ones Wildfire cannot answer yet are dismissed, as if Back was pressed. */
class Prompts(private val tab: Tab, private val events: Browser.Events) : PromptDelegate {

    override fun onAlertPrompt(session: GeckoSession, prompt: PromptDelegate.AlertPrompt): GeckoResult<PromptResponse> {
        val r = GeckoResult<PromptResponse>()
        events.onPrompt(tab, PagePrompt.Message(prompt.title ?: host(tab.url), prompt.message.orEmpty()) { r.complete(prompt.dismiss()) })
        return r
    }

    override fun onButtonPrompt(session: GeckoSession, prompt: PromptDelegate.ButtonPrompt): GeckoResult<PromptResponse> {
        val r = GeckoResult<PromptResponse>()
        events.onPrompt(tab, PagePrompt.Question(prompt.title ?: host(tab.url), prompt.message.orEmpty()) { yes ->
            r.complete(prompt.confirm(if (yes) PromptDelegate.ButtonPrompt.Type.POSITIVE else PromptDelegate.ButtonPrompt.Type.NEGATIVE))
        })
        return r
    }

    override fun onTextPrompt(session: GeckoSession, prompt: PromptDelegate.TextPrompt): GeckoResult<PromptResponse> {
        val r = GeckoResult<PromptResponse>()
        events.onPrompt(tab, PagePrompt.TextInput(prompt.title ?: host(tab.url), prompt.message.orEmpty(), prompt.defaultValue.orEmpty()) { v ->
            r.complete(if (v != null) prompt.confirm(v) else prompt.dismiss())
        })
        return r
    }

    /** A page asks for a file to upload: Android's file picker opens. */
    override fun onFilePrompt(session: GeckoSession, prompt: PromptDelegate.FilePrompt): GeckoResult<PromptResponse> {
        val r = GeckoResult<PromptResponse>()
        val multiple = prompt.type == PromptDelegate.FilePrompt.Type.MULTIPLE
        events.onFiles(prompt.mimeTypes, multiple) { uris ->
            r.complete(when {
                uris.isNullOrEmpty() -> prompt.dismiss()
                multiple -> prompt.confirm(events.context(), uris.toTypedArray())
                else -> prompt.confirm(events.context(), uris[0])
            })
        }
        return r
    }

    override fun onChoicePrompt(session: GeckoSession, prompt: PromptDelegate.ChoicePrompt): GeckoResult<PromptResponse>? {
        val options = mutableListOf<PagePrompt.Option>()
        fun add(list: Array<out PromptDelegate.ChoicePrompt.Choice>) {
            for (c in list) {
                if (c.separator) continue
                val group = c.items
                if (group != null) {
                    options += PagePrompt.Option(c.label, false, false, true, null)
                    add(group)
                } else {
                    options += PagePrompt.Option(c.label, c.selected, !c.disabled, false, c)
                }
            }
        }
        add(prompt.choices)
        val r = GeckoResult<PromptResponse>()
        if (prompt.type == PromptDelegate.ChoicePrompt.Type.MULTIPLE) {
            // null: cancelled, the page keeps what was selected before; an empty list clears it
            events.onPrompt(tab, PagePrompt.Several(prompt.title ?: "", options) { chosen ->
                r.complete(if (chosen != null) prompt.confirm(chosen.mapNotNull { it.raw }.toTypedArray()) else prompt.dismiss())
            })
            return r
        }
        events.onPrompt(tab, PagePrompt.Choice(prompt.title ?: "", options) { o ->
            val raw = o?.raw
            r.complete(if (raw != null) prompt.confirm(raw) else prompt.dismiss())
        })
        return r
    }

    /** After signing in: Wildfire asks before it keeps the password. Never in private tabs. */
    override fun onLoginSave(
        session: GeckoSession, request: PromptDelegate.AutocompleteRequest<Autocomplete.LoginSaveOption>,
    ): GeckoResult<PromptResponse>? {
        val option = request.options.firstOrNull() ?: return null
        if (!Passwords.enabled || tab.private) return GeckoResult.fromValue(request.dismiss())
        val login = option.value
        val known = Passwords.items.firstOrNull { it.origin == login.origin && it.username == login.username }
        if (known != null && known.password == login.password) return GeckoResult.fromValue(request.dismiss())
        val site = host(login.origin).ifEmpty { host(tab.url) }
        val r = GeckoResult<PromptResponse>()
        val who = login.username.ifEmpty { "this sign-in" }
        events.onPrompt(tab, PagePrompt.Question(
            if (known != null) "Update the password for $site?" else "Save the password for $site?",
            "For $who. Wildfire keeps it encrypted on this device and fills it in next time.",
        ) { yes -> r.complete(if (yes) request.confirm(option) else request.dismiss()) })
        return r
    }

    /** Several saved sign-ins fit the page: the person picks one. */
    override fun onLoginSelect(
        session: GeckoSession, request: PromptDelegate.AutocompleteRequest<Autocomplete.LoginSelectOption>,
    ): GeckoResult<PromptResponse>? {
        val opts = request.options
        if (opts.isEmpty()) return null
        if (opts.size == 1) return GeckoResult.fromValue(request.confirm(opts[0]))
        val r = GeckoResult<PromptResponse>()
        val list = opts.map { PagePrompt.Option(it.value.username.ifEmpty { "(no name)" }, false, true, false, null) }
        events.onPrompt(tab, PagePrompt.Choice("Sign in as", list) { o ->
            val i = list.indexOf(o)
            r.complete(if (i >= 0) request.confirm(opts[i]) else request.dismiss())
        })
        return r
    }
}
