package nerd.tuxmobil.fahrplan.congress.schedule

import android.content.res.Configuration
import android.os.SystemClock
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.MotionEvent.ACTION_DOWN
import android.view.MotionEvent.ACTION_MOVE
import android.view.MotionEvent.ACTION_UP
import android.view.View
import android.view.View.MeasureSpec.EXACTLY
import android.view.View.MeasureSpec.makeMeasureSpec
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import nerd.tuxmobil.fahrplan.congress.R
import org.junit.jupiter.api.Test

class HorizontalSnapScrollViewTest {

    private companion object {
        const val WIDTH = 1200
        const val HEIGHT = 1000
        const val COLUMN_WIDTH = WIDTH / 2
    }

    @Test
    fun keepsPositionWhenLayoutHappensWhileDragging() = runOnMainThread {
        val view = createView(roomsCount = 10)
        view.touch(ACTION_DOWN, x = 1100)
        view.touch(ACTION_MOVE, x = 1000)
        view.touch(ACTION_MOVE, x = 300)
        val scrollX = view.scrollX
        assertThat(scrollX).isGreaterThan(COLUMN_WIDTH)

        view.performLayout()

        assertThat(view.scrollX).isEqualTo(scrollX)
    }

    @Test
    fun continuesFromTargetColumnWhenSwipingAgainBeforeItIsReached() = runOnMainThread {
        val view = createView(roomsCount = 10, columnCount = 1)
        // The view is not attached to a window. Hence, it stays where it is released.
        repeat(2) { view.swipe(fromX = 1100, toX = 600) }
        assertThat(view.columnIndex).isEqualTo(2)
    }

    @Test
    fun activatesLastColumnWhenSwipingBeyondIt() = runOnMainThread {
        val view = createView(roomsCount = 3)
        view.swipe(fromX = 1190, toX = 10)
        assertThat(view.columnIndex).isEqualTo(1)
    }

    @Test
    fun activatesLastColumnWhenFlingingBeyondIt() = runOnMainThread {
        val view = createView(roomsCount = 3)
        view.swipe(fromX = 1190, toX = 10, durationMillis = 50)
        assertThat(view.columnIndex).isEqualTo(1)
    }

    @Test
    fun activatesNextColumnWhenFlickingShortDistance() = runOnMainThread {
        val view = createView(roomsCount = 10)
        view.swipe(fromX = 1100, toX = 1100 - COLUMN_WIDTH / 4, durationMillis = 100)
        assertThat(view.columnIndex).isEqualTo(1)
    }

    private fun runOnMainThread(block: () -> Unit) {
        // Failures must not be thrown on the main thread because this terminates the test process.
        var result = Result.success(Unit)
        InstrumentationRegistry.getInstrumentation().runOnMainSync { result = runCatching(block) }
        result.getOrThrow()
    }

    private fun createView(roomsCount: Int, columnCount: Int = 2): HorizontalSnapScrollView {
        val targetContext = InstrumentationRegistry.getInstrumentation().targetContext
        // A density of 1 makes the test independent of the device.
        val configuration = Configuration(targetContext.resources.configuration).apply { densityDpi = 160 }
        val context = ContextThemeWrapper(targetContext.createConfigurationContext(configuration), R.style.Theme_Congress)
        val layout = LayoutInflater.from(context).inflate(R.layout.schedule, null)
        val roomScroller = layout.findViewById<HorizontalScrollView>(R.id.roomScroller)
        return layout.findViewById<HorizontalSnapScrollView>(R.id.horizScroller).apply {
            setChildScroller(roomScroller)
            requestColumnCount(columnCount)
            setRoomsCount(roomsCount)
            val columnsLayout = getChildAt(0) as LinearLayout
            repeat(roomsCount) {
                columnsLayout.addView(View(context), LinearLayout.LayoutParams(COLUMN_WIDTH, HEIGHT))
            }
            performLayout()
        }
    }

    private fun View.performLayout() {
        requestLayout()
        measure(makeMeasureSpec(WIDTH, EXACTLY), makeMeasureSpec(HEIGHT, EXACTLY))
        layout(0, 0, WIDTH, HEIGHT)
    }

    private fun View.swipe(fromX: Int, toX: Int, durationMillis: Long = 1000) {
        val downTime = SystemClock.uptimeMillis()
        touch(ACTION_DOWN, fromX, downTime)
        // The finger is considered as not moving if the time between two events is too long.
        for (elapsedMillis in 10..durationMillis step 10) {
            val x = fromX + (toX - fromX) * elapsedMillis / durationMillis
            touch(ACTION_MOVE, x.toInt(), downTime, elapsedMillis)
        }
        touch(ACTION_UP, toX, downTime, durationMillis)
    }

    private fun View.touch(
        action: Int,
        x: Int,
        downTime: Long = SystemClock.uptimeMillis(),
        elapsedMillis: Long = 0,
    ) {
        val event = MotionEvent.obtain(downTime, downTime + elapsedMillis, action, x.toFloat(), HEIGHT / 2f, 0)
        dispatchTouchEvent(event)
        event.recycle()
    }

}
