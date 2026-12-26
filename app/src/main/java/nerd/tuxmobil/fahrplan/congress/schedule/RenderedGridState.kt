package nerd.tuxmobil.fahrplan.congress.schedule

import info.metadude.android.eventfahrplan.commons.temporal.Moment

/**
 * Remembers the room order and the start of the time axis of the rendered schedule grid.
 * Both affect the position of all sessions in the grid.
 */
class RenderedGridState {

    private var roomNames: List<String>? = null
    private var startsAt: Moment? = null

    fun clear() {
        roomNames = null
        startsAt = null
    }

    /**
     * Remembers the given values and returns `true` if they differ from the ones remembered before.
     */
    fun update(roomNames: List<String>, startsAt: Moment): Boolean {
        val isChanged = this.roomNames != roomNames || this.startsAt != startsAt
        this.roomNames = roomNames
        this.startsAt = startsAt
        return isChanged
    }

}
