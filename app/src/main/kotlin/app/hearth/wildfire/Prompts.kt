package app.hearth.wildfire

import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSession.PromptDelegate
import org.mozilla.geckoview.GeckoSession.PromptDelegate.PromptResponse

/** Something a page asks: a message, a yes or no, or a choice from a list (a <select>). Shown over the page, run by controller and touch. */
sealed class PagePrompt {
    abstract val title: String

    class Message(override val title: String, val text: String, val done: () -> Unit) : PagePrompt()
    class Question(override val title: String, val text: String, val answer: (Boolean) -> Unit) : PagePrompt()
    class Choice(override val title: String, val options: List<Option>, val pick: (Option?) -> Unit) : PagePrompt()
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
        // lists where several entries can be ticked come in a later version
        if (prompt.type == PromptDelegate.ChoicePrompt.Type.MULTIPLE) return null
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
        events.onPrompt(tab, PagePrompt.Choice(prompt.title ?: "", options) { o ->
            val raw = o?.raw
            r.complete(if (raw != null) prompt.confirm(raw) else prompt.dismiss())
        })
        return r
    }
}
