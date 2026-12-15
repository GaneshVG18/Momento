package app.memento

import android.appwidget.AppWidgetManager
import android.content.ComponentName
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
import app.memento.ui.onboarding.OnboardingScreen
import app.memento.ui.settings.SettingsScreen
import app.memento.ui.theme.LocalPalette
import app.memento.ui.theme.MementoTheme
import app.memento.widget.LargeWidgetReceiver
import java.time.LocalDateTime

class MainActivity : ComponentActivity() {

    private val viewModel: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            val state by viewModel.state.collectAsStateWithLifecycle()
            when (val s = state) {
                AppUiState.Loading -> MementoTheme { Blank() }
                is AppUiState.Ready -> MementoTheme(s.settings.theme, s.settings.accent) {
                    Root(s.settings, s.now)
                }
            }
        }
    }

    private enum class Screen { HOME, SETTINGS, EDIT_LIFE }

    @Composable
    private fun Root(settings: MementoSettings, now: LocalDateTime) {
        var screen by rememberSaveable { mutableStateOf(Screen.HOME) }
        val today = now.toLocalDate()
        when (val life = LifeCalculator.state(settings.life, today)) {
            LifeState.NotConfigured -> OnboardingScreen(today = today, onDone = viewModel::saveLife)
            is LifeState.Invalid -> OnboardingScreen(
                today = today,
                existing = settings.life,
                onDone = viewModel::saveLife,
            )
            is LifeState.Living -> when (screen) {
                Screen.HOME -> {
                    val message = remember(now.toLocalDate(), now.hour, settings.installSalt, settings.favourites) {
                        MessagePools.messageAt(now, settings.installSalt, Surface.HOME)
                    }
                    HomeScreen(
                        model = HomeModel(
                            config = life.config,
                            snapshot = life.snapshot,
                            grid = LifeGrid.of(life.snapshot, settings.granularity),
                            message = message,
                            isFavourite = message.id in settings.favourites,
                            canPinWidget = canPinWidget(),
                        ),
                        onOpenSettings = { screen = Screen.SETTINGS },
                        onToggleFavourite = { viewModel.toggleFavourite(message.id) },
                        onPinWidget = ::pinWidget,
                    )
                }
                Screen.SETTINGS -> SettingsScreen(
                    settings = settings,
                    versionName = BuildConfig.VERSION_NAME,
                    onBack = { screen = Screen.HOME },
                    onEditLife = { screen = Screen.EDIT_LIFE },
                    onUpdate = viewModel::update,
                    onReset = { viewModel.resetEverything(); screen = Screen.HOME },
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
}
