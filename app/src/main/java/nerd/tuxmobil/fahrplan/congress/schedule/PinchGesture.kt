package nerd.tuxmobil.fahrplan.congress.schedule

import kotlin.math.abs
import kotlin.math.hypot

/**
 * Calculates independent horizontal and vertical scale factors of a gesture with two fingers.
 *
 * The axes are chosen once when the distance between the fingers changed by more than [slop].
 * Fingers which are placed mostly above each other only scale vertically, fingers which are placed
 * mostly beside each other only scale horizontally, otherwise both axes are scaled.
 */
class PinchGesture(x0: Float, y0: Float, x1: Float, y1: Float, private val slop: Float) {

    private companion object {
        const val DOMINANT_AXIS_RATIO = 2
    }

    val focusX = (x0 + x1) / 2
    val focusY = (y0 + y1) / 2

    var scaleX = 1f
        private set
    var scaleY = 1f
        private set

    private var startSpan = hypot(x1 - x0, y1 - y0)
    private var isStarted = false
    private var isHorizontal = false
    private var isVertical = false

    fun update(x0: Float, y0: Float, x1: Float, y1: Float) {
        val spanX = abs(x1 - x0)
        val spanY = abs(y1 - y0)
        val span = hypot(spanX, spanY)
        if (!isStarted) {
            if (abs(span - startSpan) <= slop) return
            isStarted = true
            isHorizontal = spanY <= spanX * DOMINANT_AXIS_RATIO
            isVertical = spanX <= spanY * DOMINANT_AXIS_RATIO
            startSpan = span.coerceAtLeast(1f) // Avoids a jump by the distance of the slop.
        }
        val scale = span / startSpan
        if (isHorizontal) scaleX = scale
        if (isVertical) scaleY = scale
    }

}
