package site.nnetwork.nlaws.nativeui

import android.content.Context
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.ViewConfiguration
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import kotlin.math.abs

/**
 * Allows pull-to-refresh gestures starting inside the top safe header zone (<= 168dp,
 * covering the top app bar, page title header, and top tab strip).
 * Any touch/scroll starting in the page body, scrollable lists, or modals/sheets
 * bypasses SwipeRefreshLayout completely so accidental reloads never occur.
 */
class HeaderOnlySwipeRefreshLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : SwipeRefreshLayout(context, attrs) {

    private val headerZonePx: Float = 168f * resources.displayMetrics.density
    private val touchSlop: Int = ViewConfiguration.get(context).scaledTouchSlop
    private var allowGestureFromHeader = false
    private var startX = 0f
    private var startY = 0f

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                startX = ev.x
                startY = ev.y
                allowGestureFromHeader = ev.y <= headerZonePx
                if (!allowGestureFromHeader) {
                    return false
                }
            }
            MotionEvent.ACTION_MOVE -> {
                if (!allowGestureFromHeader) {
                    return false
                }
                val dx = abs(ev.x - startX)
                val dy = ev.y - startY
                if (dy < -touchSlop || (dx > touchSlop && dx > abs(dy))) {
                    allowGestureFromHeader = false
                    return false
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                allowGestureFromHeader = false
            }
        }
        return super.onInterceptTouchEvent(ev)
    }
}
