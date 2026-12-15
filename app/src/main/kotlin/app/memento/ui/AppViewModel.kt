package app.memento.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.memento.core.life.LifeConfig
import app.memento.core.settings.MementoSettings
import app.memento.mementoApp
import app.memento.widget.WidgetRefresh
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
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

    fun update(transform: (MementoSettings) -> MementoSettings) {
        viewModelScope.launch {
            repo.update(transform)
            WidgetRefresh.refreshNow(getApplication())
        }
    }

    fun resetEverything() {
        viewModelScope.launch {
            repo.reset()
            WidgetRefresh.refreshNow(getApplication())
        }
    }
}
