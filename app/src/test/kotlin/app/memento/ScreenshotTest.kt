package app.memento

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.memento.core.messages.MessageLibrary
import app.memento.core.schedule.QuietHours
import app.memento.core.settings.ThemeMode
import app.memento.ui.lines.LinesScreen
import app.memento.ui.reminders.RemindersScreen
import app.memento.ui.home.HomeScreen
import app.memento.ui.onboarding.OnboardingScreen
import app.memento.ui.onboarding.OnboardingStep
import app.memento.ui.settings.SettingsScreen
import app.memento.ui.theme.MementoTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Renders each screen on a simulated phone close to the OnePlus Nord 4 (440 x 980 dp) and
 * saves a PNG under app/src/test/screenshots. Run with ./gradlew :app:recordRoborazziDebug.
 * These are rendered by Robolectric on a computer, not captured from a real phone.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w440dp-h980dp-xxhdpi")
class ScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    private fun shot(name: String) = compose.onRoot().captureRoboImage("src/test/screenshots/$name.png")

    @Test
    fun onboardingWelcome() {
        compose.setContent { MementoTheme(ThemeMode.LIGHT) { OnboardingScreen(today = Fixtures.today, onDone = {}) } }
        shot("01_onboarding_welcome_light")
    }

    @Test
    fun onboardingBirthDark() {
        compose.setContent {
            MementoTheme(ThemeMode.DARK) {
                OnboardingScreen(today = Fixtures.today, onDone = {}, startAt = OnboardingStep.BIRTH)
            }
        }
        shot("02_onboarding_birth_dark")
    }

    @Test
    fun onboardingHorizon() {
        compose.setContent {
            MementoTheme(ThemeMode.LIGHT) {
                OnboardingScreen(today = Fixtures.today, onDone = {}, existing = Fixtures.config, startAt = OnboardingStep.HORIZON)
            }
        }
        shot("03_onboarding_horizon_light")
    }

    @Test
    fun homeLight() {
        compose.setContent { MementoTheme(ThemeMode.LIGHT) { HomeScreen(Fixtures.home(), {}, {}, {}) } }
        shot("04_home_light")
    }

    @Test
    fun homeBlack() {
        compose.setContent { MementoTheme(ThemeMode.BLACK) { HomeScreen(Fixtures.home(), {}, {}, {}) } }
        shot("05_home_black")
    }

    @Test
    fun settingsDark() {
        compose.setContent {
            MementoTheme(ThemeMode.DARK) {
                SettingsScreen(Fixtures.settings(ThemeMode.DARK), "1.0.0", {}, {}, {}, {})
            }
        }
        shot("06_settings_dark")
    }

    @Test
    fun remindersLight() {
        compose.setContent {
            MementoTheme(ThemeMode.LIGHT) {
                RemindersScreen(
                    settings = Fixtures.settings().copy(
                        notificationsEnabled = true,
                        quietHours = QuietHours(enabled = true),
                    ),
                    onBack = {},
                    onUpdate = {},
                    onSample = {},
                )
            }
        }
        shot("07_reminders_light")
    }

    @Test
    fun linesDark() {
        val saved = MessageLibrary.all.take(3).map { it.id }.toSet()
        compose.setContent {
            MementoTheme(ThemeMode.DARK) { LinesScreen(favourites = saved, onBack = {}, onToggle = {}) }
        }
        shot("08_lines_dark")
    }
}
