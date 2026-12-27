package nerd.tuxmobil.fahrplan.congress.schedule

import android.content.Context
import android.util.AttributeSet
import android.view.GestureDetector
import android.view.GestureDetector.SimpleOnGestureListener
import android.view.MotionEvent
import android.view.MotionEvent.ACTION_CANCEL
import android.view.MotionEvent.ACTION_DOWN
import android.view.MotionEvent.ACTION_MOVE
import android.view.MotionEvent.ACTION_UP
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.widget.HorizontalScrollView
import androidx.annotation.IntRange
import androidx.annotation.VisibleForTesting
import androidx.core.view.children
import androidx.core.view.forEach
import androidx.core.view.get
import androidx.core.view.updateLayoutParams
import info.metadude.android.eventfahrplan.commons.logging.Logging
import nerd.tuxmobil.fahrplan.congress.R
import nerd.tuxmobil.fahrplan.congress.repositories.AppRepository
import kotlin.Int.Companion.MAX_VALUE
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

class HorizontalSnapScrollView(context: Context, attrs: AttributeSet) : HorizontalScrollView(context, attrs) {

    companion object {
        private const val LOG_TAG = "HorizontalSnapScrollView"
        private const val FLING_COLUMN_MULTIPLIER = 3

        /**
         * Minimum velocity in dp per second to move on to the next column regardless of the distance.
         */
        private const val FLICK_VELOCITY_THRESHOLD = 400

        /**
         * Slightly longer than the scroll animation of [HorizontalScrollView] which takes 250 ms.
         */
        private const val GLIDE_DURATION_MILLIS = 300L

        @VisibleForTesting
        const val SWIPE_DISTANCE_THRESHOLD = 5

        @VisibleForTesting
        const val SWIPE_VELOCITY_THRESHOLD = 2800

        @VisibleForTesting
        const val SWIPE_VELOCITY_THRESHOLD_UNREACHABLE = MAX_VALUE

        /**
         * Calculates the number of columns to display at a time based on the physical dimensions and
         * the screen density of the device and the column count of the schedule. Further limiting
         * factors are a maximum column count to be displayed and a minimum column width.
         */
        @VisibleForTesting
        fun calculateDisplayColumnCount(
            availablePixels: Int,
            columnsCount: Int,
            maxColumnCountForLayout: Int,
            densityScaleFactor: Float,
            minColumnWidthDip: Int
        ): Int {
            val columnCountLimit = columnsCount.coerceAtMost(maxColumnCountForLayout)
            if (columnCountLimit == 1) {
                return 1
            }
            val availableDips = availablePixels.toFloat() / densityScaleFactor
            val minWidthColumnCount = floor((availableDips / minColumnWidthDip).toDouble()).toInt()
            val columnCount = minWidthColumnCount.coerceAtMost(columnCountLimit)
            return 1.coerceAtLeast(columnCount)
        }
    }

    private val logging = Logging.get()
    private val gestureDetector: GestureDetector
    private var horizontalSnapScrollState = HorizontalSnapScrollState(logging)
    private val swipeThresholdVelocity
        get() = if (AppRepository.readFastSwipingEnabled()) SWIPE_VELOCITY_THRESHOLD else SWIPE_VELOCITY_THRESHOLD_UNREACHABLE
    private lateinit var roomNames: HorizontalScrollView

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private var touchStartX = 0f

    /**
     * True while the columns follow the finger.
     */
    private var isDragging = false

    /**
     * True while the columns move to the active column after they have been released.
     */
    private var isGliding = false

    private val startGlide = Runnable {
        smoothScrollTo(horizontalSnapScrollState.calculateScrollToXPosition(columnIndex), 0)
    }

    private val finishGlide = Runnable {
        isGliding = false
        if (!isDragging) {
            scrollToColumn(columnIndex, fast = true)
        }
    }

    /**
     * Get currently displayed column index
     * @return index (0..n)
     */
    val columnIndex: Int
        get() = horizontalSnapScrollState.activeColumnIndex

    /**
     * The number of columns displayed at a time.
     */
    val displayColumnCount: Int
        get() = horizontalSnapScrollState.displayColumnCount

    private var requestedColumnCount = GridZoom.DEFAULT_COLUMN_COUNT

    /**
     * The upper limit for the number of columns displayed at a time.
     */
    val maxDisplayColumnCount: Int
        get() = when (requestedColumnCount) {
            GridZoom.DEFAULT_COLUMN_COUNT -> resources.getInteger(R.integer.max_cols)
            else -> requestedColumnCount
        }

    init {
        horizontalSnapScrollState = horizontalSnapScrollState.copy(
            logging = horizontalSnapScrollState.logging,
            xStart = horizontalSnapScrollState.xStart,
            displayColumnCount = resources.getInteger(R.integer.max_cols),
            roomsCount = horizontalSnapScrollState.roomsCount,
            columnWidth = 0,
            activeColumnIndex = horizontalSnapScrollState.activeColumnIndex
        )
        overScrollMode = OVER_SCROLL_NEVER
        gestureDetector = GestureDetector(context, YScrollDetector())
        setOnTouchListener(OnTouchListener())
    }

    internal inner class YScrollDetector : SimpleOnGestureListener() {
        override fun onDown(motionEvent: MotionEvent): Boolean {
            val xStart = motionEvent.x.toInt()
            logging.d(LOG_TAG, "onDown -> xStart: $xStart, measuredWidth: $measuredWidth")
            val startColumnIndex = if (isGliding) {
                // The columns are still on their way. The next swipe starts where they are heading to.
                columnIndex.coerceAtMost(horizontalSnapScrollState.maxColumnIndex)
            } else {
                ((scrollX * horizontalSnapScrollState.displayColumnCount).toFloat() / measuredWidth).roundToInt()
            }
            horizontalSnapScrollState = horizontalSnapScrollState.copy(
                logging = horizontalSnapScrollState.logging,
                xStart = xStart,
                displayColumnCount = horizontalSnapScrollState.displayColumnCount,
                roomsCount = horizontalSnapScrollState.roomsCount,
                columnWidth = horizontalSnapScrollState.columnWidth,
                activeColumnIndex = startColumnIndex
            )
            return super.onDown(motionEvent)
        }

        override fun onFling(
            start: MotionEvent?,
            end: MotionEvent,
            velocityX: Float,
            velocityY: Float
        ): Boolean {
            if (start != null) {
                val normalizedVelocityX = velocityX / resources.displayMetrics.density
                val columns = ceil((normalizedVelocityX / swipeThresholdVelocity * FLING_COLUMN_MULTIPLIER).toDouble()).toInt()

                logging.d(LOG_TAG, "onFling -> $velocityX/$velocityY $normalizedVelocityX $columns")

                if (isLongEnough(start = start.x, end = end.x, SWIPE_DISTANCE_THRESHOLD) && isFastEnough(velocity = normalizedVelocityX, swipeThresholdVelocity)) {
                    val targetColumnIndex = (horizontalSnapScrollState.activeColumnIndex - columns)
                        .coerceIn(0, horizontalSnapScrollState.maxColumnIndex)
                    scrollToColumn(targetColumnIndex, fast = false)
                    return true
                }
                val isHorizontal = abs(velocityX) > abs(velocityY)
                if (isHorizontal && isDragging && isFastEnough(normalizedVelocityX, FLICK_VELOCITY_THRESHOLD)) {
                    val targetColumnIndex = horizontalSnapScrollState.calculateOnFlickColumnIndex(end.x.toInt(), velocityX)
                    scrollToColumn(targetColumnIndex, fast = false)
                    return true
                }
            }
            return super.onFling(start, end, velocityX, velocityY)
        }
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            ACTION_DOWN -> {
                touchStartX = event.x
                isDragging = false
                removeCallbacks(startGlide)
                removeCallbacks(finishGlide)
            }
            ACTION_MOVE -> if (abs(event.x - touchStartX) > touchSlop) {
                isDragging = true
            }
        }
        val isHandled = super.dispatchTouchEvent(event)
        if (event.actionMasked == ACTION_UP || event.actionMasked == ACTION_CANCEL) {
            isDragging = false
            if (isGliding) {
                removeCallbacks(finishGlide)
                postDelayed(finishGlide, GLIDE_DURATION_MILLIS)
            }
        }
        return isHandled
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        return super.onTouchEvent(event)
    }

    override fun onInterceptTouchEvent(event: MotionEvent): Boolean {
        gestureDetector.onTouchEvent(event)
        return super.onInterceptTouchEvent(event)
    }

    /**
     * Sets the rooms count which is used to calculate the room column dimensions.
     * If the view has already been measured the dimensions are recalculated right away
     * because [onSizeChanged] is not invoked again unless the size of the view changes.
     */
    fun setRoomsCount(@IntRange(from = 1) roomsCount: Int) {
        val roomsCountChanged = horizontalSnapScrollState.roomsCount != roomsCount
        horizontalSnapScrollState = horizontalSnapScrollState.copy(roomsCount = roomsCount)
        if (roomsCountChanged && measuredWidth > 0) {
            updateColumnDimensions()
        }
    }

    /**
     * Sets the number of columns to be displayed at a time.
     * See [GridZoom.columnCount] for details.
     */
    fun requestColumnCount(columnCount: Int) {
        val isChanged = requestedColumnCount != columnCount
        requestedColumnCount = columnCount
        if (isChanged && measuredWidth > 0) {
            updateColumnDimensions()
        }
    }

    fun scrollToColumn(col: Int, fast: Boolean) {
        val scrollTo = horizontalSnapScrollState.calculateScrollToXPosition(col)
        removeCallbacks(startGlide)
        removeCallbacks(finishGlide)
        logging.d(LOG_TAG, "scroll to col $col/$scrollTo ${getChildAt(0).measuredWidth}")
        if (fast) {
            if (isGliding) {
                isGliding = false
                smoothScrollBy(0, 0) // Replaces the running animation.
            }
            scrollTo(scrollTo, 0)
            roomNames.scrollTo(scrollTo, 0)
        } else {
            isGliding = true
            post(startGlide)
            postDelayed(finishGlide, GLIDE_DURATION_MILLIS)
        }
        horizontalSnapScrollState = horizontalSnapScrollState.copy(
            logging = horizontalSnapScrollState.logging,
            xStart = horizontalSnapScrollState.xStart,
            displayColumnCount = horizontalSnapScrollState.displayColumnCount,
            roomsCount = horizontalSnapScrollState.roomsCount,
            columnWidth = horizontalSnapScrollState.columnWidth,
            activeColumnIndex = col
        )
    }

    private inner class OnTouchListener : View.OnTouchListener {
        override fun onTouch(view: View, event: MotionEvent): Boolean {
            logging.d(LOG_TAG, "onTouch")
            if (gestureDetector.onTouchEvent(event)) {
                // logging.d(LOG_TAG, "gesture detector consumed event")
                return false
            } else if (event.action == ACTION_UP || event.action == ACTION_CANCEL) {
                val scrollX = event.x.toInt()

                scrollToColumn(horizontalSnapScrollState.calculateOnTouchColumnIndex(scrollX), fast = false)
                return true
            }
            return false
        }
    }

    override fun onSizeChanged(width: Int, height: Int, oldWidth: Int, oldHeight: Int) {
        logging.d(LOG_TAG, "onSizeChanged -> $oldWidth, $oldHeight, $width, $height, measuredWidth: $measuredWidth")
        super.onSizeChanged(width, height, oldWidth, oldHeight)
        updateColumnDimensions()
    }

    /**
     * Calculates the number of columns to display and the column width
     * based on the current [getMeasuredWidth] and rooms count.
     */
    private fun updateColumnDimensions() {
        val displayColumnCount = if (horizontalSnapScrollState.isRoomsCountInitialized()) {
            calculateDisplayColumnCount(
                availablePixels = measuredWidth,
                columnsCount = horizontalSnapScrollState.roomsCount,
                maxColumnCountForLayout = maxDisplayColumnCount,
                densityScaleFactor = resources.displayMetrics.density,
                minColumnWidthDip = when (requestedColumnCount) {
                    GridZoom.DEFAULT_COLUMN_COUNT -> resources.getInteger(R.integer.min_width_dip)
                    else -> GridZoom.MIN_COLUMN_WIDTH_DIP
                }
            )
        } else {
            1
        }
        horizontalSnapScrollState = horizontalSnapScrollState.copy(displayColumnCount = displayColumnCount)
        val newItemWidth = horizontalSnapScrollState.calculateColumnWidth(measuredWidth)
        logging.d(LOG_TAG, """item width: $newItemWidth ${newItemWidth.toFloat() / resources.displayMetrics.density}dp""")
        columnWidth = newItemWidth
    }

    override fun onScrollChanged(scrollX: Int, scrollY: Int, oldScrollX: Int, oldScrollY: Int) {
        super.onScrollChanged(scrollX, scrollY, oldScrollX, oldScrollY)
        // logging.d(LOG_TAG, "onScrollChanged -> scrolled from $oldScrollX to $scrollX")
        roomNames.scrollTo(scrollX, 0)
    }

    fun setChildScroller(titleScrollView: HorizontalScrollView) {
        roomNames = titleScrollView
    }

    var columnWidth: Int
        get() {
            check(horizontalSnapScrollState.isRoomsCountInitialized()) {
                """The "roomsCount" field must be initialized before invoking "getColumnWidth"."""
            }
            return horizontalSnapScrollState.columnWidth
        }
        private set(pixels) {
            logging.d(LOG_TAG, "setColumnWidth: $pixels")
            horizontalSnapScrollState = horizontalSnapScrollState.copy(
                logging = horizontalSnapScrollState.logging,
                xStart = horizontalSnapScrollState.xStart,
                displayColumnCount = horizontalSnapScrollState.displayColumnCount,
                roomsCount = horizontalSnapScrollState.roomsCount,
                columnWidth = pixels,
                activeColumnIndex = horizontalSnapScrollState.activeColumnIndex
            )

            if (pixels == 0) {
                return
            }

            val container = firstChild
            container.forEach {
                it.updateLayoutParams {
                    width = horizontalSnapScrollState.columnWidth
                }
            }
            container.measure(
                MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED),
                MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
            )

            roomNames.firstChild.children.forEach {
                it.updateLayoutParams {
                    width = horizontalSnapScrollState.columnWidth
                }
            }

            scrollToColumn(horizontalSnapScrollState.activeColumnIndex, fast = true)
        }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        // Room columns are rendered when they become visible which triggers a layout pass while they
        // are moving. Do not jump to the active column then. It is reached when the movement ends.
        if (!isDragging && !isGliding) {
            scrollToColumn(horizontalSnapScrollState.activeColumnIndex, fast = true)
        }
    }
}

private val ViewGroup.firstChild
    get() = get(0) as ViewGroup

/**
 * Returns a boolean indicating if the velocity is fast enough for a fling-scroll.
 */
@VisibleForTesting
fun isFastEnough(velocity: Float, threshold: Int) =
    abs(velocity) > threshold

/**
 * Returns a boolean indicating if the absolute distance between two values is big enough for a fling-scroll.
 */
@VisibleForTesting
fun isLongEnough(start: Float, end: Float, threshold: Int) =
    abs(start - end) > threshold
