package app.memento.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.memento.core.life.LifeConfig
import app.memento.core.settings.MementoSettings
import app.memento.core.settings.SettingsCodec
import app.memento.core.story.Chapter
import app.memento.core.story.Person
import app.memento.core.story.Story
import app.memento.core.schedule.ReminderKind
import app.memento.mementoApp
import app.memento.notify.Reminders
import app.memento.widget.WidgetRefresh
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

sealed interface AppUiState {
    data object Loading : AppUiState
    data class Ready(val settings: MementoSettings, val now: LocalDateTime) : AppUiState
}

class AppViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = app.mementoApp.settings

    /** The local clock, ticking on the minute so the day rolls over while the app is open. */
    private val clock: Flow<LocalDateTime> = flow {
        while (true) {
            val now = LocalDateTime.now()
            emit(now)
            val next = now.truncatedTo(ChronoUnit.MINUTES).plusMinutes(1)
            delay(ChronoUnit.MILLIS.between(now, next).coerceAtLeast(250))
        }
    }

    val state: StateFlow<AppUiState> = combine(repo.settings, clock) { s, now -> AppUiState.Ready(s, now) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppUiState.Loading)

    fun saveLife(config: LifeConfig) = update { it.copy(life = config) }

    fun toggleFavourite(id: String) = update {
        it.copy(favourites = if (id in it.favourites) it.favourites - id else it.favourites + id)
    }

    /** Writes, replaces or (with blank text) removes the line for week cell [index]. */
    fun setWeekNote(index: Int, text: String) = update { s ->
        val birth = s.life?.birthDate ?: return@update s
        s.copy(weekNotes = Story.withNote(s.weekNotes, birth, index, text))
    }

    fun saveChapter(chapter: Chapter) = update { s ->
        s.copy(chapters = (s.chapters.filter { it.id != chapter.id } + chapter).take(Story.MAX_CHAPTERS))
    }

    fun deleteChapter(id: String) = update { s -> s.copy(chapters = s.chapters.filter { it.id != id }) }

    fun savePerson(person: Person) = update { s ->
        val i = s.people.indexOfFirst { it.id == person.id }
        val people = if (i >= 0) s.people.toMutableList().also { it[i] = person } else s.people + person
        s.copy(people = people.take(Story.MAX_PEOPLE))
    }

    fun deletePerson(id: String) = update { s -> s.copy(people = s.people.filter { it.id != id }) }

    fun update(transform: (MementoSettings) -> MementoSettings) {
        viewModelScope.launch {
            repo.update(transform)
            WidgetRefresh.refreshNow(getApplication())
            Reminders.rescheduleAll(getApplication(), repo.current())
        }
    }

    fun resetEverything() {
        viewModelScope.launch {
            repo.reset()
            WidgetRefresh.refreshNow(getApplication())
            Reminders.rescheduleAll(getApplication(), repo.current())
            for (kind in ReminderKind.entries) Reminders.cancel(getApplication(), kind)
        }
    }

    /** Shows today's line for a kind right now, so the person can see what a reminder looks like. */
    fun sendSample(kind: ReminderKind) {
        viewModelScope.launch {
            val settings = repo.current()
            Reminders.post(getApplication(), settings, kind, Reminders.messageFor(settings, kind, LocalDate.now()))
        }
    }

    /** The backup file's text: the same versioned JSON the app stores internally. */
    suspend fun exportText(): String = SettingsCodec.encode(repo.current())

    /** Replaces the settings with a backup's. Returns false, changing nothing, if it isn't one. */
    suspend fun restore(text: String): Boolean {
        val salt = repo.current().installSalt
        val result = SettingsCodec.decode(text, fallbackSalt = salt)
        if (result !is SettingsCodec.DecodeResult.Ok) return false
        repo.update { result.settings }
        WidgetRefresh.refreshNow(getApplication())
        Reminders.rescheduleAll(getApplication(), repo.current())
        return true
    }
}
