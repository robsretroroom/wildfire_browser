package app.hearth.wildfire

import android.content.Context
import android.view.MotionEvent
import org.mozilla.geckoview.GeckoView
import org.mozilla.geckoview.PanZoomController

/** The web page's view. It sees every finger on the page before the engine does, and tells [a] how far it scrolls, for the bars. */
class PageView(context: Context, private val a: MainActivity) : GeckoView(context) {
    /** Where the view stood when the finger came down. */
    private var stood = 0f

    override fun onTouchEvent(event: MotionEvent): Boolean {
        // the cursor's presses are made by Wildfire itself
        if (a.ownTouch) return super.onTouchEvent(event)
        val stands = event.rawY - event.y
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                stood = stands
                a.finger.down(event.rawX, event.rawY)
                val id = a.finger.id
                val answer = { taken: Boolean -> a.pushed(a.finger.answer(id, taken)) }
                val standIn = MainActivity.touchAnswer
                if (standIn != null) { super.onTouchEvent(event); standIn(answer) }
                else onTouchEventForDetailResult(event).accept({ answer(it?.handledResult() == PanZoomController.INPUT_RESULT_HANDLED_CONTENT) }, { answer(false) })
                return true
            }
            MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_CANCEL -> a.finger.lose()
            MotionEvent.ACTION_MOVE -> a.pushed(a.finger.move(event.rawX, event.rawY))
        }
        // the page may glide under the header meanwhile: the engine gets the finger's own way, or it would take it for one that stands still
        val moved = stands - stood
        event.offsetLocation(0f, moved)
        val taken = super.onTouchEvent(event)
        event.offsetLocation(0f, -moved)
        return taken
    }
}
