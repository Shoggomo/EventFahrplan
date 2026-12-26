package nerd.tuxmobil.fahrplan.congress.schedule.observables

import androidx.annotation.VisibleForTesting
import info.metadude.android.eventfahrplan.commons.temporal.Moment
import info.metadude.android.eventfahrplan.commons.temporal.Moment.Companion.MINUTES_OF_ONE_DAY
import nerd.tuxmobil.fahrplan.congress.schedule.Conference
import nerd.tuxmobil.fahrplan.congress.schedule.FahrplanFragment
import nerd.tuxmobil.fahrplan.congress.schedule.FahrplanFragment.Companion.FIFTEEN_MINUTES
import nerd.tuxmobil.fahrplan.congress.schedule.FahrplanViewModel
import nerd.tuxmobil.fahrplan.congress.schedule.TimeSegment
import nerd.tuxmobil.fahrplan.congress.schedule.TimeSegment.Companion.TIME_GRID_MINIMUM_SEGMENT_HEIGHT

/**
 * Payload of the observable [timeTextViewParameters][FahrplanViewModel.timeTextViewParameters]
 * property in the [FahrplanViewModel] which is observed by the [FahrplanFragment].
 * Parameters to be used to inflate and configure a time text view.
 */
@Suppress("DataClassPrivateConstructor")
internal data class TimeTextViewParameter @VisibleForTesting constructor(
    val height: Int,
    val titleText: String,
    val isNow: Boolean,
) {

    companion object {

        private val SEGMENT_MINUTES = listOf(FIFTEEN_MINUTES, 30, 60)

        /**
         * Returns a list of parameters to be used to inflate and configure a time text view.
         *
         * The time text view show time information as hours and minutes at an interval of
         * [FIFTEEN_MINUTES]. All segments for an event day look the same with an exception
         * for the time text view which matches the current system time (now).
         *
         * If segments are too small to fit a text of [minimumTextHeight] then segments of 30 or
         * 60 minutes are used which start at the half or full hour.
         *
         * An event day can exceed midnight.
         */
        fun parametersOf(
                nowMoment: Moment,
                conference: Conference,
                normalizedBoxHeight: Int,
                useDeviceTimeZone: Boolean,
                minimumTextHeight: Int = 0,
        ): List<TimeTextViewParameter> {
            val parameters = mutableListOf<TimeTextViewParameter>()
            var sessionStartsAt = conference.firstSessionStartsAt
            var sessionStartsAtMinutes = sessionStartsAt.minuteOfDay
            val segmentMinutes = SEGMENT_MINUTES
                .firstOrNull { it * normalizedBoxHeight / TIME_GRID_MINIMUM_SEGMENT_HEIGHT >= minimumTextHeight }
                ?: SEGMENT_MINUTES.last()
            var timeSegment: TimeSegment
            val minutesToAdd = if (conference.spansMultipleDays) MINUTES_OF_ONE_DAY else 0
            val lastSessionEndsAtMinutes = conference.lastSessionEndsAt.minuteOfDay + minutesToAdd
            while (sessionStartsAtMinutes < lastSessionEndsAtMinutes) {
                val minutes = if (segmentMinutes == FIFTEEN_MINUTES) {
                    FIFTEEN_MINUTES
                } else {
                    (segmentMinutes - sessionStartsAtMinutes % segmentMinutes)
                        .coerceAtMost(lastSessionEndsAtMinutes - sessionStartsAtMinutes)
                }
                val height = minutes * normalizedBoxHeight / TIME_GRID_MINIMUM_SEGMENT_HEIGHT
                timeSegment = TimeSegment.ofMoment(sessionStartsAt)
                val isToday = nowMoment in conference.timeFrame
                val isNow = isToday && timeSegment.isMatched(nowMoment, minutes)
                val titleText = timeSegment.getFormattedText(conference.timeZoneOffset, useDeviceTimeZone)
                val parameter = TimeTextViewParameter(
                    height = height,
                    titleText = if (minutes < segmentMinutes && height < minimumTextHeight) "" else titleText,
                    isNow = isNow,
                )
                parameters.add(parameter)
                sessionStartsAt = sessionStartsAt.plusMinutes(minutes.toLong())
                sessionStartsAtMinutes += minutes
            }
            return parameters
        }
    }

}
