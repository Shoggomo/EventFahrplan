package nerd.tuxmobil.fahrplan.congress.schedule

import com.google.common.truth.Truth.assertThat
import info.metadude.android.eventfahrplan.commons.temporal.Moment
import org.junit.jupiter.api.Test

class RenderedGridStateTest {

    private val startsAt = Moment.ofEpochMilli(0)
    private val state = RenderedGridState().apply { update(listOf("Room 1", "Room 2"), startsAt) }

    @Test
    fun `update returns false when neither rooms nor start change`() {
        assertThat(state.update(listOf("Room 1", "Room 2"), Moment.ofEpochMilli(0))).isFalse()
    }

    @Test
    fun `update returns true when rooms change but their number stays the same`() {
        assertThat(state.update(listOf("Room 1", "Room 3"), startsAt)).isTrue()
    }

    @Test
    fun `update returns true when the time axis starts at another time`() {
        assertThat(state.update(listOf("Room 1", "Room 2"), startsAt.plusMinutes(30))).isTrue()
    }

}
