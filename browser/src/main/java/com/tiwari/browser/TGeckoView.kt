package com.tiwari.browser

import android.content.Context
import android.util.AttributeSet
import android.view.MotionEvent
import org.mozilla.geckoview.GeckoView
import org.mozilla.geckoview.PanZoomController

/** GeckoView that also records, per touch gesture, whether the web page itself may own the gesture. Pull-to-refresh is allowed only when Gecko reports that the page cannot scroll up and does not handle the touch itself. Unknown = not allowed. */
class TGeckoView(c: Context, a: AttributeSet? = null) : GeckoView(c, a) {
    @Volatile var pullOk = false
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) pullOk = false
        val r = super.onTouchEventForDetailResult(event)
        r.accept({ d ->
            pullOk = d != null && d.handledResult() != PanZoomController.INPUT_RESULT_HANDLED_CONTENT &&
                (d.scrollableDirections() and PanZoomController.SCROLLABLE_FLAG_TOP) == 0
        }, { pullOk = false })
        return true
    }
}
