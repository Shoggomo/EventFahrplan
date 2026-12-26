package nerd.tuxmobil.fahrplan.congress.schedule

import kotlin.math.roundToInt

/**
 * Zoom of the schedule grid. Rows and columns are zoomed independently of each other.
 *
 * @param rowHeightPercent Height of the rows in relation to their default height.
 * @param columnCount Number of room columns to be displayed at a time. It is reduced if there are
 * fewer rooms or if columns would become too narrow. Use [DEFAULT_COLUMN_COUNT] to let the layout decide.
 */
data class GridZoom(
    val rowHeightPercent: Int = DEFAULT_ROW_HEIGHT_PERCENT,
    val columnCount: Int = DEFAULT_COLUMN_COUNT,
) {

    companion object {
        const val DEFAULT_ROW_HEIGHT_PERCENT = 100
        const val DEFAULT_COLUMN_COUNT = 0
        const val MIN_COLUMN_WIDTH_DIP = 80

        private const val MIN_ROW_HEIGHT_PERCENT = 20
        private const val MAX_ROW_HEIGHT_PERCENT = 150
        private const val OVERVIEW_ROW_HEIGHT_PERCENT = 30
        private const val OVERVIEW_COLUMN_WIDTH_DIP = 110
        private const val MIN_SCALE = 0.01f
        private const val COMPACT_ROW_HEIGHT_PERCENT = 70
        private const val COMPACT_COLUMN_WIDTH_DIP = 120

        /**
         * Returns the zoom which shows many hours and rooms at once in a grid of the given width.
         */
        fun overviewOf(gridWidthDip: Float) = GridZoom(
            rowHeightPercent = OVERVIEW_ROW_HEIGHT_PERCENT,
            columnCount = (gridWidthDip / OVERVIEW_COLUMN_WIDTH_DIP).toInt().coerceAtLeast(1),
        )
    }

    /**
     * Returns the zoom after a pinch gesture with the given scale factors. The [columnCount] is
     * kept if the [displayColumnCount] does not change.
     *
     * @param displayColumnCount Number of columns which are displayed before the gesture.
     * @param maxColumnCount Number of columns which can be displayed at most.
     */
    fun scaledBy(scaleX: Float, scaleY: Float, displayColumnCount: Int, maxColumnCount: Int): GridZoom {
        val newColumnCount = (displayColumnCount / scaleX.coerceAtLeast(MIN_SCALE))
            .roundToInt()
            .coerceIn(1, maxColumnCount.coerceAtLeast(1))
        return GridZoom(
            rowHeightPercent = (rowHeightPercent * scaleY).roundToInt().coerceIn(MIN_ROW_HEIGHT_PERCENT, MAX_ROW_HEIGHT_PERCENT),
            columnCount = if (newColumnCount == displayColumnCount) columnCount else newColumnCount,
        )
    }

    /**
     * Returns the given vertical scale factor limited to the supported row heights.
     */
    fun limitScaleY(scaleY: Float) = scaleY.coerceIn(
        MIN_ROW_HEIGHT_PERCENT.toFloat() / rowHeightPercent,
        MAX_ROW_HEIGHT_PERCENT.toFloat() / rowHeightPercent,
    )

    fun calculateBoxHeight(defaultBoxHeight: Int) =
        (defaultBoxHeight * rowHeightPercent / 100f).roundToInt().coerceAtLeast(1)

    /**
     * Returns whether session cards are too small to show more than the title.
     */
    fun isCompact(columnWidthDip: Float) =
        rowHeightPercent < COMPACT_ROW_HEIGHT_PERCENT || columnWidthDip < COMPACT_COLUMN_WIDTH_DIP

}
