package nerd.tuxmobil.fahrplan.congress.favoritesimport

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeContentPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import nerd.tuxmobil.fahrplan.congress.BuildConfig
import nerd.tuxmobil.fahrplan.congress.R
import nerd.tuxmobil.fahrplan.congress.designsystem.buttons.ButtonText
import nerd.tuxmobil.fahrplan.congress.designsystem.dialogs.AlertDialog
import nerd.tuxmobil.fahrplan.congress.designsystem.dialogs.AlertDialogTitle
import nerd.tuxmobil.fahrplan.congress.designsystem.inputs.TextFieldOutlined
import nerd.tuxmobil.fahrplan.congress.designsystem.texts.Text
import nerd.tuxmobil.fahrplan.congress.favoritesimport.FavoritesImportResult.Imported
import nerd.tuxmobil.fahrplan.congress.favoritesimport.FavoritesImportResult.InvalidLink
import nerd.tuxmobil.fahrplan.congress.favoritesimport.FavoritesImportResult.OtherConference
import nerd.tuxmobil.fahrplan.congress.favoritesimport.FavoritesImportResult.ScheduleNotLoaded

@Composable
internal fun FavoritesImportDialog(
    uiState: FavoritesImportUiState,
    onImport: (link: String) -> Unit,
    onDismiss: () -> Unit,
) {
    when (uiState) {
        FavoritesImportUiState.LinkInput -> LinkInputDialog(onImport, onDismiss)
        is FavoritesImportUiState.Result -> ResultDialog(uiState.result, onDismiss)
    }
}

@Composable
private fun LinkInputDialog(onImport: (link: String) -> Unit, onDismiss: () -> Unit) {
    var link by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue()) }
    AlertDialog(
        title = { AlertDialogTitle(stringResource(R.string.favorites_import_title)) },
        text = {
            Column {
                Text(stringResource(R.string.favorites_import_message))
                TextFieldOutlined(
                    value = link,
                    onValueChange = { link = it },
                    singleLine = true,
                    modifier = Modifier
                        .padding(top = 16.dp)
                        .fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            ButtonText(enabled = link.text.isNotBlank(), onClick = { onImport(link.text) }) {
                Text(stringResource(R.string.favorites_import_action))
            }
        },
        dismissButton = {
            ButtonText(onClick = onDismiss) {
                Text(stringResource(android.R.string.cancel))
            }
        },
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.safeContentPadding(),
    )
}

@Composable
private fun ResultDialog(result: FavoritesImportResult, onDismiss: () -> Unit) {
    AlertDialog(
        title = { AlertDialogTitle(stringResource(R.string.favorites_import_title)) },
        text = { Text(result.toMessage()) },
        confirmButton = {
            ButtonText(onClick = onDismiss) {
                Text(stringResource(R.string.OK))
            }
        },
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.safeContentPadding(),
    )
}

@Composable
private fun FavoritesImportResult.toMessage() = when (this) {
    is Imported -> listOfNotNull(
        pluralStringResource(R.plurals.favorites_import_new, newCount, newCount),
        if (alreadyFavoriteCount == 0) null
        else pluralStringResource(R.plurals.favorites_import_already_favorite, alreadyFavoriteCount, alreadyFavoriteCount),
        if (notFoundCount == 0) null
        else pluralStringResource(R.plurals.favorites_import_not_found, notFoundCount, notFoundCount),
    ).joinToString("\n")

    InvalidLink -> stringResource(R.string.favorites_import_error_invalid_link)
    is OtherConference -> stringResource(
        R.string.favorites_import_error_other_conference,
        conference,
        BuildConfig.FAVORITES_LINK_CONFERENCE,
    )
    ScheduleNotLoaded -> stringResource(R.string.favorites_import_error_schedule_not_loaded)
}
