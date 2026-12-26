package nerd.tuxmobil.fahrplan.congress.schedule

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource

class GridZoomTest {

    @ParameterizedTest(name = "{0}dp wide -> {1} columns")
    @CsvSource("60, 1", "373, 3", "770, 7")
    fun `overviewOf returns as many columns as fit`(gridWidthDip: Float, columnCount: Int) {
        assertThat(GridZoom.overviewOf(gridWidthDip).columnCount).isEqualTo(columnCount)
    }

    @ParameterizedTest(name = "{0}% of {1} -> {2}")
    @CsvSource("100, 49, 49", "30, 49, 15", "20, 2, 1")
    fun `calculateBoxHeight scales the default height`(rowHeightPercent: Int, defaultBoxHeight: Int, boxHeight: Int) {
        assertThat(GridZoom(rowHeightPercent = rowHeightPercent).calculateBoxHeight(defaultBoxHeight)).isEqualTo(boxHeight)
    }

    @ParameterizedTest(name = "scale {0}/{1} -> {2}%, {3} columns")
    @CsvSource(
        "1.0, 0.5, 50, 0", // columns are left to the layout
        "0.5, 1.0, 100, 2",
        "0.0, 0.0, 20, 4",
        "9.0, 9.0, 150, 0",
    )
    fun `scaledBy zooms rows and columns within their limits`(scaleX: Float, scaleY: Float, rowHeightPercent: Int, columnCount: Int) {
        val gridZoom = GridZoom().scaledBy(scaleX, scaleY, displayColumnCount = 1, maxColumnCount = 4)
        assertThat(gridZoom).isEqualTo(GridZoom(rowHeightPercent, columnCount))
    }

    @Test
    fun `isCompact returns true for low rows or narrow columns only`() {
        assertThat(GridZoom().isCompact(columnWidthDip = 140f)).isFalse()
        assertThat(GridZoom().isCompact(columnWidthDip = 110f)).isTrue()
        assertThat(GridZoom(rowHeightPercent = 50).isCompact(columnWidthDip = 300f)).isTrue()
    }

}
