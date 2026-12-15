package app.memento

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import app.memento.core.story.Story
import app.memento.ui.components.LifeGridView
import app.memento.ui.story.ChaptersScreen
import app.memento.ui.story.PeopleScreen
import app.memento.ui.story.StorySection
import app.memento.ui.story.WeekSheetContent
import app.memento.ui.story.WeeksScreen
import app.memento.ui.theme.LocalPalette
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

    /** The part of the home screen under the grid: chapters, written weeks and people. */
    @Test
    fun homeStoryLight() {
        compose.setContent {
            MementoTheme(ThemeMode.LIGHT) {
                Column(Modifier.fillMaxSize().background(LocalPalette.current.background).padding(horizontal = 24.dp)) {
                    Spacer(Modifier.height(24.dp))
                    LifeGridView(Fixtures.home().grid, description = "", noted = Fixtures.story().notedCells, bands = Fixtures.story().bands)
                    StorySection(Fixtures.story(), {}, {}, {})
                }
            }
        }
        shot("09_home_story_light")
    }

    @Test
    fun homeStoryBlack() {
        compose.setContent {
            MementoTheme(ThemeMode.BLACK) {
                Column(Modifier.fillMaxSize().background(LocalPalette.current.background).padding(horizontal = 24.dp)) {
                    Spacer(Modifier.height(24.dp))
                    val story = Fixtures.story(ThemeMode.BLACK)
                    LifeGridView(Fixtures.home().grid, description = "", noted = story.notedCells, bands = story.bands)
                    StorySection(story, {}, {}, {})
                }
            }
        }
        shot("10_home_story_black")
    }

    @Test
    fun weekSheetDark() {
        val story = Fixtures.story(ThemeMode.DARK)
        val birth = Fixtures.config.birthDate
        val week = Story.weekIndex(birth, java.time.LocalDate.of(2014, 7, 3))
        compose.setContent {
            MementoTheme(ThemeMode.DARK) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.9f)).padding(16.dp), contentAlignment = Alignment.Center) {
                    WeekSheetContent(story, week, {}, { _, _ -> }, {})
                }
            }
        }
        shot("11_week_sheet_dark")
    }

    @Test
    fun weeksWrittenLight() {
        compose.setContent { MementoTheme(ThemeMode.LIGHT) { WeeksScreen(Fixtures.story(), {}, { _, _ -> }) } }
        shot("12_weeks_written_light")
    }

    @Test
    fun chaptersLight() {
        val s = Fixtures.storySettings()
        compose.setContent {
            MementoTheme(ThemeMode.LIGHT) { ChaptersScreen(s.chapters, Fixtures.config.birthDate, Fixtures.today, {}, {}, {}) }
        }
        shot("13_chapters_light")
    }

    @Test
    fun chapterEditorDark() {
        val s = Fixtures.storySettings()
        compose.setContent {
            MementoTheme(ThemeMode.DARK) {
                ChaptersScreen(s.chapters, Fixtures.config.birthDate, Fixtures.today, {}, {}, {}, startEditing = s.chapters.last())
            }
        }
        shot("14_chapter_editor_dark")
    }

    @Test
    fun peopleBlack() {
        val story = Fixtures.story(ThemeMode.BLACK)
        compose.setContent {
            MementoTheme(ThemeMode.BLACK) {
                PeopleScreen(story.people, java.time.DayOfWeek.SUNDAY, true, {}, {}, {}, {}, {})
            }
        }
        shot("15_people_black")
    }

    @Test
    fun personEditorLight() {
        val story = Fixtures.story()
        compose.setContent {
            MementoTheme(ThemeMode.LIGHT) {
                PeopleScreen(story.people, java.time.DayOfWeek.SUNDAY, false, {}, {}, {}, {}, {}, startEditing = story.people.first().person)
            }
        }
        shot("16_person_editor_light")
    }

    @Test
    fun settingsStoryLight() {
        compose.setContent {
            MementoTheme(ThemeMode.LIGHT) {
                SettingsScreen(Fixtures.storySettings(), "1.3.0", {}, {}, {}, {})
            }
        }
        shot("17_settings_light")
    }
}
