package nerd.tuxmobil.fahrplan.congress.schedule

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource

class PinchGestureTest {

    /**
     * The first finger stays at 0/0 while the second finger moves from its start position by a
     * small step, which decides on the axes, to its end position.
     */
    @ParameterizedTest(name = "{0}/{1} to {4}/{5} -> {6}/{7}")
    @CsvSource(
        "0, 100,    0, 200,     0, 400,   1.0, 2.0", // vertical
        "100, 0,    200, 0,     400, 0,   2.0, 1.0", // horizontal
        "100, 100,  200, 200,   100, 100, 0.5, 0.5", // diagonal
        "0, 100,    0, 105,     0, 95,    1.0, 1.0", // within the slop
    )
    fun `update scales along the axes of the fingers`(
        startX: Float, startY: Float, stepX: Float, stepY: Float, endX: Float, endY: Float, scaleX: Float, scaleY: Float,
    ) {
        val gesture = PinchGesture(0f, 0f, startX, startY, slop = 10f)
        gesture.update(0f, 0f, stepX, stepY)
        gesture.update(0f, 0f, endX, endY)
        assertThat(gesture.scaleX).isWithin(0.001f).of(scaleX)
        assertThat(gesture.scaleY).isWithin(0.001f).of(scaleY)
    }

}
