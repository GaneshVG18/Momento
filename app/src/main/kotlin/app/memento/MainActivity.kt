package app.memento

import android.app.WallpaperManager
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.widget.Toast
import android.content.ComponentName
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import app.memento.core.life.LifeCalculator
import app.memento.core.life.LifeGrid
import app.memento.core.life.LifeState
import app.memento.core.messages.MessagePools
import app.memento.core.messages.Surface
import app.memento.core.settings.MementoSettings
import app.memento.ui.AppUiState
import app.memento.ui.AppViewModel
import app.memento.ui.home.HomeModel
import app.memento.ui.home.HomeScreen
import app.memento.ui.lines.LinesScreen
import app.memento.ui.reminders.RemindersScreen
import app.memento.ui.onboarding.OnboardingScreen
import app.memento.ui.settings.SettingsScreen
import app.memento.ui.story.ChaptersScreen
import app.memento.ui.story.PeopleScreen
import app.memento.ui.story.StoryModel
import app.memento.ui.story.WeeksScreen
import app.memento.wallpaper.WeeksWallpaperService
import app.memento.ui.theme.LocalPalette
import app.memento.ui.theme.MementoTheme
import app.memento.widget.LargeWidgetReceiver
import java.time.LocalDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {

    private val viewModel: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            val state by viewModel.state.collectAsStateWithLifecycle()
            when (val s = state) {
                AppUiState.Loading -> MementoTheme { Blank() }
                is AppUiState.Ready -> MementoTheme(s.settings.theme, s.settings.accent, motion = animationsOn()) {
                    Root(s.settings, s.now)
                }
            }
        }
    }

    /** Respects "Remove animations" and developer animation scales of zero. */
    private fun animationsOn(): Boolean =
        android.provider.Settings.Global.getFloat(contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f

    private enum class Screen { HOME, SETTINGS, EDIT_LIFE, REMINDERS, LINES, WEEKS, CHAPTERS, PEOPLE }

    @Composable
    private fun Root(settings: MementoSettings, now: LocalDateTime) {
        var screen by rememberSaveable { mutableStateOf(Screen.HOME) }
        var storyBack by rememberSaveable { mutableStateOf(Screen.HOME) }
        var backupNote by rememberSaveable { mutableStateOf<String?>(null) }
        val today = now.toLocalDate()
        when (val life = LifeCalculator.state(settings.life, today)) {
            LifeState.NotConfigured -> OnboardingScreen(today = today, onDone = viewModel::saveLife)
            is LifeState.Invalid -> OnboardingScreen(
                today = today,
                existing = settings.life,
                onDone = viewModel::saveLife,
            )
            is LifeState.Living -> {
                val grid = LifeGrid.of(life.snapshot, settings.granularity)
                val story = StoryModel.of(settings, life.snapshot, grid)
                when (screen) {
                Screen.HOME -> {
                    val message = remember(now.toLocalDate(), now.hour, settings.installSalt, settings.favourites) {
                        MessagePools.messageAt(now, settings.installSalt, Surface.HOME)
                    }
                    HomeScreen(
                        model = HomeModel(
                            config = life.config,
                            snapshot = life.snapshot,
                            grid = grid,
                            message = message,
                            isFavourite = message.id in settings.favourites,
                            canPinWidget = canPinWidget(),
                            story = story,
                        ),
                        onOpenSettings = { screen = Screen.SETTINGS },
                        onToggleFavourite = { viewModel.toggleFavourite(message.id) },
                        onPinWidget = ::pinWidget,
                        onSaveNote = viewModel::setWeekNote,
                        onOpenWeeks = { storyBack = Screen.HOME; screen = Screen.WEEKS },
                        onOpenChapters = { storyBack = Screen.HOME; screen = Screen.CHAPTERS },
                        onOpenPeople = { storyBack = Screen.HOME; screen = Screen.PEOPLE },
                    )
                }
                Screen.WEEKS -> WeeksScreen(story, onBack = { screen = storyBack }, onSave = viewModel::setWeekNote)
                Screen.CHAPTERS -> ChaptersScreen(
                    chapters = settings.chapters,
                    birth = life.snapshot.birthDate,
                    today = today,
                    onBack = { screen = storyBack },
                    onSave = viewModel::saveChapter,
                    onDelete = viewModel::deleteChapter,
                )
                Screen.PEOPLE -> PeopleScreen(
                    people = story.people,
                    nudgeDay = settings.peopleNudgeDay,
                    remindersOn = settings.notificationsEnabled,
                    onBack = { screen = storyBack },
                    onSave = viewModel::savePerson,
                    onDelete = viewModel::deletePerson,
                    onNudgeDay = { day -> viewModel.update { it.copy(peopleNudgeDay = day) } },
                    onOpenReminders = { screen = Screen.REMINDERS },
                )
                Screen.SETTINGS -> SettingsScreen(
                    settings = settings,
                    versionName = BuildConfig.VERSION_NAME,
                    onBack = { screen = Screen.HOME },
                    onEditLife = { screen = Screen.EDIT_LIFE },
                    onUpdate = viewModel::update,
                    onReset = { viewModel.resetEverything(); screen = Screen.HOME },
                    onOpenReminders = { screen = Screen.REMINDERS },
                    onOpenLines = { screen = Screen.LINES },
                    onOpenChapters = { storyBack = Screen.SETTINGS; screen = Screen.CHAPTERS },
                    onOpenPeople = { storyBack = Screen.SETTINGS; screen = Screen.PEOPLE },
                    onOpenWeeks = { storyBack = Screen.SETTINGS; screen = Screen.WEEKS },
                    onSetWallpaper = ::openWallpaperPicker,
                    onExport = { uri -> exportTo(uri) { backupNote = it } },
                    onRestore = { uri -> restoreFrom(uri) { backupNote = it } },
                    backupNote = backupNote,
                )
                Screen.REMINDERS -> RemindersScreen(
                    settings = settings,
                    onBack = { screen = Screen.SETTINGS },
                    onUpdate = viewModel::update,
                    onSample = viewModel::sendSample,
                )
                Screen.LINES -> LinesScreen(
                    favourites = settings.favourites,
                    onBack = { screen = Screen.SETTINGS },
                    onToggle = viewModel::toggleFavourite,
                )
                Screen.EDIT_LIFE -> OnboardingScreen(
                    today = today,
                    existing = life.config,
                    onCancel = { screen = Screen.SETTINGS },
                    onDone = { viewModel.saveLife(it); screen = Screen.SETTINGS },
                )
                }
            }
        }
    }

    @Composable
    private fun Blank() {
        Box(Modifier.fillMaxSize().background(LocalPalette.current.background))
    }

    private fun canPinWidget(): Boolean =
        AppWidgetManager.getInstance(this).isRequestPinAppWidgetSupported

    /** Asks the launcher to place the large widget. The launcher shows its own confirmation. */
    private fun pinWidget() {
        val manager = AppWidgetManager.getInstance(this)
        if (manager.isRequestPinAppWidgetSupported) {
            manager.requestPinAppWidget(ComponentName(this, LargeWidgetReceiver::class.java), null, null)
        }
    }

    /** Opens Android's own preview of the weeks wallpaper; the person sets it there. */
    private fun openWallpaperPicker() {
        val direct = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER)
            .putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, ComponentName(this, WeeksWallpaperService::class.java))
        val opened = runCatching { startActivity(direct) }.isSuccess ||
            runCatching { startActivity(Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER)) }.isSuccess
        if (!opened) Toast.makeText(this, "This phone has no live wallpaper picker.", Toast.LENGTH_LONG).show()
    }

    private fun exportTo(uri: Uri, report: (String) -> Unit) {
        lifecycleScope.launch {
            val ok = runCatching {
                val text = viewModel.exportText()
                withContext(Dispatchers.IO) {
                    contentResolver.openOutputStream(uri, "wt")?.use { it.write(text.toByteArray(Charsets.UTF_8)) }
                        ?: error("No output stream")
                }
            }.isSuccess
            report(if (ok) "Backup saved." else "The backup couldn't be written there. Try another place.")
        }
    }

    private fun restoreFrom(uri: Uri, report: (String) -> Unit) {
        lifecycleScope.launch {
            val text = runCatching {
                withContext(Dispatchers.IO) {
                    contentResolver.openInputStream(uri)?.use { input ->
                        val bytes = input.readNBytesCompat(MAX_BACKUP_BYTES + 1)
                        if (bytes.size > MAX_BACKUP_BYTES) null else bytes.toString(Charsets.UTF_8)
                    }
                }
            }.getOrNull()
            val ok = text != null && viewModel.restore(text)
            report(if (ok) "Backup restored." else "That file isn't a MEMENTO backup, so nothing changed.")
        }
    }

    private companion object {
        /** A real backup is a few kilobytes, even with years of weekly lines; anything far larger is not one. */
        const val MAX_BACKUP_BYTES = 2 * 1024 * 1024
    }
}

/** Reads at most [limit] bytes (InputStream.readNBytes needs API 33). */
private fun java.io.InputStream.readNBytesCompat(limit: Int): ByteArray {
    val out = java.io.ByteArrayOutputStream()
    val buffer = ByteArray(8 * 1024)
    while (out.size() < limit) {
        val read = read(buffer, 0, minOf(buffer.size, limit - out.size()))
        if (read < 0) break
        out.write(buffer, 0, read)
    }
    return out.toByteArray()
}
