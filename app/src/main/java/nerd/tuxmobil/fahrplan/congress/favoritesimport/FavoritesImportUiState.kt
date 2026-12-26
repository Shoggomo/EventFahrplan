package nerd.tuxmobil.fahrplan.congress.favoritesimport

sealed interface FavoritesImportUiState {
    data object LinkInput : FavoritesImportUiState
    data class Result(val result: FavoritesImportResult) : FavoritesImportUiState
}
