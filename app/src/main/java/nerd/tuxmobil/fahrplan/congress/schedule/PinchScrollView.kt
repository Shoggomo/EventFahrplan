package nerd.tuxmobil.fahrplan.congress.schedule

import android.content.Context
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.MotionEvent.ACTION_CANCEL
import android.view.MotionEvent.ACTION_DOWN
import android.view.MotionEvent.ACTION_MOVE
import android.view.MotionEvent.ACTION_POINTER_DOWN
import android.view.MotionEvent.ACTION_POINTER_UP
import android.view.MotionEvent.ACTION_UP
import android.view.ViewConfiguration
import androidx.core.widget.NestedScrollView

/**
 * Vertical scroll view which reports pinch gestures.
 *
 * As soon as a second finger touches the view all further events are withheld from this view and
 * its children until all fingers are lifted, so that nothing is scrolled or clicked by accident.
 */
class PinchScrollView(context: Context, attrs: AttributeSet) : NestedScrollView(context, attrs) {

    interface OnPinchListener {
        fun onPinch(gesture: PinchGesture)
        fun onPinchEnd(gesture: PinchGesture)
        fun onPinchCancel()
    }

    var onPinchListener: OnPinchListener? = null

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
    private var gesture: PinchGesture? = null
    private var isWithholdingEvents = false

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            ACTION_DOWN -> isWithholdingEvents = false
            ACTION_POINTER_DOWN -> if (!isWithholdingEvents) {
                isWithholdingEvents = true
                cancelTouches(event)
                parent?.requestDisallowInterceptTouchEvent(true)
                gesture = PinchGesture(event.getX(0), event.getY(0), event.getX(1), event.getY(1), touchSlop)
            }
        }
        if (!isWithholdingEvents) {
            return super.dispatchTouchEvent(event)
        }
        val currentGesture = gesture ?: return true
        when (event.actionMasked) {
            ACTION_MOVE -> {
                currentGesture.update(event.getX(0), event.getY(0), event.getX(1), event.getY(1))
                onPinchListener?.onPinch(currentGesture)
            }

            ACTION_POINTER_UP, ACTION_UP -> {
                gesture = null
                onPinchListener?.onPinchEnd(currentGesture)
            }

            ACTION_CANCEL -> {
                gesture = null
                onPinchListener?.onPinchCancel()
            }
        }
        return true
    }

    private fun cancelTouches(event: MotionEvent) {
        val cancelEvent = MotionEvent.obtain(event).apply { action = ACTION_CANCEL }
        super.dispatchTouchEvent(cancelEvent)
        cancelEvent.recycle()
    }

}
