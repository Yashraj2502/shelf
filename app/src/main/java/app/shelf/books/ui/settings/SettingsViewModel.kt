package app.shelf.books.ui.settings

import android.net.Uri
import android.util.Log
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.shelf.books.R
import app.shelf.books.ShelfApplication
import app.shelf.books.backup.Backup
import app.shelf.books.backup.Backups
import app.shelf.books.backup.BadBackup
import app.shelf.books.backup.Fault
import app.shelf.books.backup.Reminder
import app.shelf.books.data.BookRepository
import app.shelf.books.data.ShelfPreferences
import app.shelf.books.domain.arrangeShelves
import app.shelf.books.domain.lettersChoice
import app.shelf.books.domain.showsLetters
import app.shelf.books.ui.Notices
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** What the backup part of the page is doing. */
sealed interface BackupStep {
    data object Ready : BackupStep
    data object Saving : BackupStep
    data object Reading : BackupStep

    /** The file is whole. My library is still as it was. */
    data class Asking(val backup: Backup) : BackupStep
    data object Replacing : BackupStep
}

class SettingsViewModel(
    private val books: BookRepository,
    private val preferences: ShelfPreferences,
    private val backups: Backups,
    private val reminder: Reminder,
    private val notices: Notices,
    private val saved: SavedStateHandle,
) : ViewModel() {
    var isOpen by mutableStateOf(saved.get<Boolean>(OPEN) == true)
        private set

    var step by mutableStateOf<BackupStep>(BackupStep.Ready)
        private set

    @get:StringRes
    var problem by mutableStateOf<Int?>(null)
        private set

    var hasSafetyCopy by mutableStateOf(backups.hasSafetyCopy)
        private set

    /** What I chose, even if Android does not allow the message. */
    val wantsReminder = reminder.isOn.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    var canRemind by mutableStateOf(reminder.isAllowed())
        private set

    /** I switched it on, but said no to Android's question. */
    var reminderRefused by mutableStateOf(false)
        private set

    val lastBackup = preferences.lastBackup.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val library = books.books.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val letters = combine(books.books, preferences.letters) { books, choice -> showsLetters(choice, arrangeShelves(books).size) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    fun open() {
        isOpen = true
        saved[OPEN] = true
        // At the start of the app the copy of an interrupted restore may not have been in its place yet.
        hasSafetyCopy = backups.hasSafetyCopy
    }

    fun close() {
        // My library is about to be another one, so there is nothing to go back to yet.
        if (step == BackupStep.Replacing) return
        isOpen = false
        saved[OPEN] = false
        problem = null
        reminderRefused = false
        cancelRestore()
    }

    fun save(target: Uri) = work(BackupStep.Saving, R.string.backup_not_saved) {
        backups.save(target)
        notices.show(R.string.backup_saved)
        BackupStep.Ready
    }

    fun read(source: Uri) = work(BackupStep.Reading, R.string.backup_not_read) { BackupStep.Asking(backups.read(source)) }

    fun readSafetyCopy() = work(BackupStep.Reading, R.string.backup_not_read) { BackupStep.Asking(backups.readSafetyCopy()) }

    /** I have seen what is in the file and want it. */
    fun restore() {
        val backup = (step as? BackupStep.Asking)?.backup ?: return
        work(BackupStep.Replacing, R.string.backup_not_restored) {
            try {
                backups.replace(backup)
            } finally {
                backups.forget(backup)
                hasSafetyCopy = backups.hasSafetyCopy
            }
            notices.show(R.string.backup_restored)
            BackupStep.Ready
        }
    }

    fun cancelRestore() {
        val backup = (step as? BackupStep.Asking)?.backup ?: return
        step = BackupStep.Ready
        viewModelScope.launch(Dispatchers.IO) { backups.forget(backup) }
    }

    fun noFilePicker() {
        problem = R.string.backup_no_picker
    }

    private fun work(doing: BackupStep, @StringRes failed: Int, action: suspend () -> BackupStep) {
        if (step != BackupStep.Ready && doing != BackupStep.Replacing) return
        step = doing
        problem = null
        // An old message would lie on top of the question, and its Undo would change the wrong library.
        notices.clear()
        viewModelScope.launch {
            step = try {
                action()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Files come from other apps, which fail in their own ways.
                Log.e("Shelf", "Backup: $doing failed", e)
                problem = when ((e as? BadBackup)?.fault.takeIf { doing == BackupStep.Reading }) {
                    Fault.NotABackup -> R.string.backup_not_ours
                    Fault.Damaged -> R.string.backup_damaged
                    Fault.TooNew -> R.string.backup_too_new
                    Fault.TooBig -> R.string.backup_too_big
                    null -> failed
                }
                BackupStep.Ready
            }
        }
    }

    /** I may have changed it in Android's settings in the meantime. */
    fun checkReminder() {
        canRemind = reminder.isAllowed()
        if (canRemind) reminderRefused = false
    }

    /** After Android's question, or without it when the answer is known. */
    fun switchReminderOn() {
        checkReminder()
        if (canRemind) setReminder(true) else reminderRefused = true
    }

    fun switchReminderOff() = setReminder(false)

    private fun setReminder(on: Boolean) {
        problem = null
        viewModelScope.launch {
            try {
                reminder.set(on)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("Shelf", "The reminder could not be changed", e)
                problem = R.string.reminder_failed
            }
        }
    }

    fun toggleLetters() {
        val shown = !letters.value
        viewModelScope.launch {
            preferences.setLetters(lettersChoice(shown, arrangeShelves(books.books.first()).size))
        }
    }

    companion object {
        private const val OPEN = "settings_open"

        val Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as ShelfApplication).container
                SettingsViewModel(container.books, container.preferences, container.backups, container.reminder, container.notices, createSavedStateHandle())
            }
        }
    }
}
