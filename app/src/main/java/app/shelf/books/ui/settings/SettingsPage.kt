package app.shelf.books.ui.settings

import android.app.UiModeManager
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.shelf.books.BuildConfig
import app.shelf.books.R
import app.shelf.books.ui.BarButton
import app.shelf.books.ui.SwitchRow
import app.shelf.books.ui.theme.ShelfTheme
import app.shelf.books.ui.theme.ShelfType

@Composable
fun SettingsPage(model: SettingsViewModel) {
    val colors = ShelfTheme.colors
    val context = LocalContext.current
    val letters by model.letters.collectAsStateWithLifecycle()
    Box(
        Modifier
            .fillMaxSize()
            .background(colors.background)
            // Taps between the buttons must not reach the shelf below.
            .pointerInput(Unit) {}
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState()),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
            Box(Modifier.padding(start = 12.dp, top = 12.dp)) {
                BarButton(stringResource(R.string.back), ShelfType.StrongButton, colors.ink, onClick = model::close)
            }
            Column(
                Modifier.padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = stringResource(R.string.settings_title),
                    style = ShelfType.Heading,
                    color = colors.ink,
                    modifier = Modifier.semantics { heading() },
                )
                Column {
                    val dark = isSystemInDarkTheme()
                    SwitchRow(stringResource(R.string.settings_dark), dark) {
                        // Android remembers this for the app. Until it is used, the app follows the phone.
                        context.getSystemService(UiModeManager::class.java)
                            .setApplicationNightMode(if (dark) UiModeManager.MODE_NIGHT_NO else UiModeManager.MODE_NIGHT_YES)
                    }
                    SwitchRow(stringResource(R.string.settings_letters), letters, model::toggleLetters)
                    Text(
                        text = stringResource(R.string.settings_letters_note),
                        style = ShelfType.FieldNote,
                        color = colors.secondary,
                        modifier = Modifier.padding(end = 70.dp),
                    )
                }
                HorizontalDivider(color = colors.line)
                BackupSection(model)
                Text(
                    text = stringResource(R.string.settings_version, BuildConfig.VERSION_NAME),
                    style = ShelfType.FieldNote,
                    color = colors.secondary,
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
        }
    }
}
