package nerd.tuxmobil.fahrplan.congress.favoritesimport

sealed interface FavoritesImportResult {

    /**
     * The link has been processed. [notFoundCount] is the number of sessions which are part of the
     * link but not of the schedule.
     */
    data class Imported(
        val newCount: Int,
        val alreadyFavoriteCount: Int,
        val notFoundCount: Int,
    ) : FavoritesImportResult

    data object InvalidLink : FavoritesImportResult
    data class OtherConference(val conference: String) : FavoritesImportResult
    data object ScheduleNotLoaded : FavoritesImportResult

}
