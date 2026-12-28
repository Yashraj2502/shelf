package app.shelf.books.ui.settings

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.provider.Settings
import android.text.format.DateUtils
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.shelf.books.R
import app.shelf.books.backup.Backup
import app.shelf.books.domain.Book
import app.shelf.books.ui.BarButton
import app.shelf.books.ui.MainButton
import app.shelf.books.ui.SwitchRow
import app.shelf.books.ui.theme.FixedColors
import app.shelf.books.ui.theme.ShelfTheme
import app.shelf.books.ui.theme.ShelfType
import java.time.LocalDate

/** The words of a quiet button line up with the text above, not the room around them. */
private val InLine = Modifier.offset(x = (-8).dp)

@Composable
fun BackupSection(model: SettingsViewModel) {
    val colors = ShelfTheme.colors
    val last by model.lastBackup.collectAsStateWithLifecycle()
    val library by model.library.collectAsStateWithLifecycle()
    val create = rememberLauncherForActivityResult(CreateDocument("application/zip")) { it?.let(model::save) }
    val open = rememberLauncherForActivityResult(OpenDocument()) { it?.let(model::read) }
    fun pick(launch: () -> Unit) = try {
        launch()
    } catch (_: ActivityNotFoundException) {
        model.noFilePicker()
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(
            text = stringResource(R.string.backup_title),
            style = ShelfType.SectionTitle,
            color = colors.ink,
            modifier = Modifier.semantics { heading() },
        )
        Text(stringResource(R.string.backup_about), style = ShelfType.LongText, color = colors.ink)
        LastBackup(last)
        when (val step = model.step) {
            is BackupStep.Asking -> Question(step.backup, library, model::cancelRestore, model::restore)
            else -> {
                val busy = step != BackupStep.Ready
                MainButton(
                    text = stringResource(if (step == BackupStep.Saving) R.string.backup_saving else R.string.backup_save),
                    onClick = { pick { create.launch("shelf-backup-${LocalDate.now()}.zip") } },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                )
                MainButton(
                    text = stringResource(
                        when (step) {
                            BackupStep.Reading -> R.string.backup_reading
                            BackupStep.Replacing -> R.string.backup_replacing
                            else -> R.string.backup_restore
                        },
                    ),
                    // Some apps do not know that a backup is a zip, so every file can be picked. It is checked anyway.
                    onClick = { pick { open.launch(arrayOf("*/*")) } },
                    enabled = !busy,
                    background = Color.Transparent,
                    color = colors.ink,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, colors.ink, CircleShape),
                )
                if (model.hasSafetyCopy && !busy) {
                    BarButton(stringResource(R.string.backup_go_back), ShelfType.TextButton, colors.secondary, InLine, model::readSafetyCopy)
                }
            }
        }
        ReminderSwitch(model)
        model.problem?.let {
            Text(
                text = stringResource(it),
                style = ShelfType.LongText,
                color = colors.error,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive },
            )
        }
    }
}

/** Shows what will really happen: it is off when Android does not let Shelf show a message. */
@Composable
private fun ReminderSwitch(model: SettingsViewModel) {
    val colors = ShelfTheme.colors
    val context = LocalContext.current
    val wanted by model.wantsReminder.collectAsStateWithLifecycle()
    val ask = rememberLauncherForActivityResult(RequestPermission()) { model.switchReminderOn() }
    LifecycleResumeEffect(model) {
        model.checkReminder()
        onPauseOrDispose {}
    }
    val on = wanted && model.canRemind
    Column {
        SwitchRow(stringResource(R.string.reminder_switch), on) {
            when {
                on -> model.switchReminderOff()
                model.canRemind -> model.switchReminderOn()
                else -> ask.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        if (on) {
            Text(
                text = stringResource(R.string.reminder_note),
                style = ShelfType.FieldNote,
                color = colors.secondary,
                modifier = Modifier.padding(end = 70.dp),
            )
        }
        if (!model.canRemind && (wanted || model.reminderRefused)) {
            Text(
                text = stringResource(R.string.reminder_blocked),
                style = ShelfType.LongText,
                color = colors.error,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
            BarButton(stringResource(R.string.reminder_allow), ShelfType.TextButton, colors.ink, InLine) {
                context.startActivity(
                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
                )
            }
        }
    }
}

@Composable
private fun LastBackup(time: Long?) {
    val text = if (time == null) stringResource(R.string.backup_none) else day(time)
    FlowRow(
        Modifier
            .fillMaxWidth()
            .background(if (time == null) FixedColors.Mustard else FixedColors.Sky, RoundedCornerShape(16.dp))
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = 20.dp, vertical = 18.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(R.string.backup_last), style = ShelfType.FieldText, color = FixedColors.DarkText)
        Text(text, style = ShelfType.SectionTitle, color = FixedColors.DarkText)
    }
}

/** "Today", "3 days ago", or the date if it is longer ago. */
@Composable
private fun day(time: Long): String =
    DateUtils.getRelativeTimeSpanString(time, System.currentTimeMillis(), DateUtils.DAY_IN_MILLIS).toString()

@Composable
private fun summary(books: List<Book>): String {
    val volumes = books.sumOf { it.ownedVolumes.size }
    return listOfNotNull(
        pluralStringResource(R.plurals.backup_books, books.size, books.size),
        stringResource(R.string.backup_owned, books.count { it.isOwned }),
        if (volumes == 0) null else pluralStringResource(R.plurals.backup_volumes, volumes, volumes),
    ).joinToString(", ")
}

@Composable
private fun Question(backup: Backup, library: List<Book>, onCancel: () -> Unit, onRestore: () -> Unit) {
    val colors = ShelfTheme.colors
    val context = LocalContext.current
    val date = DateUtils.formatDateTime(
        context,
        backup.savedAt,
        DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_YEAR or DateUtils.FORMAT_SHOW_TIME,
    )
    Column(
        Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(stringResource(R.string.backup_ask), style = ShelfType.Warning, color = colors.ink)
        Text(stringResource(R.string.backup_from, date, summary(backup.books)), style = ShelfType.LongText, color = colors.ink)
        Text(stringResource(R.string.backup_now, summary(library)), style = ShelfType.LongText, color = colors.ink)
        Text(stringResource(R.string.backup_keeps_copy), style = ShelfType.FieldNote, color = colors.secondary)
    }
    MainButton(stringResource(R.string.backup_replace), onRestore, Modifier.fillMaxWidth())
    MainButton(
        text = stringResource(R.string.add_cancel),
        onClick = onCancel,
        background = colors.field,
        color = colors.ink,
        modifier = Modifier.fillMaxWidth(),
    )
}
