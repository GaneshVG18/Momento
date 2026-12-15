package app.memento

import app.memento.core.life.Granularity
import app.memento.core.life.LifeCalculator
import app.memento.core.life.LifeConfig
import app.memento.core.life.LifeGrid
import app.memento.core.messages.MessagePools
import app.memento.core.messages.Surface
import app.memento.core.settings.MementoSettings
import app.memento.core.settings.ThemeMode
import app.memento.core.story.Chapter
import app.memento.core.story.Frequency
import app.memento.core.story.Person
import app.memento.core.story.Story
import app.memento.ui.home.HomeModel
import app.memento.ui.story.StoryModel
import java.time.LocalDate
import java.time.LocalDateTime

/** A made-up person for screenshots: born 16 Dec 1996, viewed on 15 Dec 2026, 80-year horizon. */
object Fixtures {
    val today: LocalDate = LocalDate.of(2026, 12, 15)
    val now: LocalDateTime = today.atTime(9, 30)
    val config = LifeConfig(LocalDate.of(1996, 12, 16), 80)

    fun settings(theme: ThemeMode = ThemeMode.LIGHT, life: LifeConfig? = config) =
        MementoSettings(life = life, theme = theme, installSalt = 7L)

    /** A life with a few written weeks, three chapters and two people, for the story screens. */
    fun storySettings(theme: ThemeMode = ThemeMode.LIGHT): MementoSettings {
        val birth = config.birthDate
        var notes = emptyMap<LocalDate, String>()
        for ((date, text) in listOf(
            LocalDate.of(2014, 7, 3) to "First week at college. The hostel fan never stopped.",
            LocalDate.of(2018, 5, 28) to "Last exam. Walked home the long way.",
            LocalDate.of(2025, 7, 2) to "First day at the new job.",
            LocalDate.of(2026, 12, 11) to "Built a thing that counts my weeks.",
            LocalDate.of(2009, 3, 20) to "Won the school chess final.",
        )) {
            notes = Story.withNote(notes, birth, Story.weekIndex(birth, date), text)
        }
        return settings(theme).copy(
            weekNotes = notes,
            chapters = listOf(
                Chapter("s", "School, Vizag", LocalDate.of(2002, 6, 10), LocalDate.of(2014, 4, 30)),
                Chapter("c", "College", LocalDate.of(2014, 7, 1), LocalDate.of(2018, 5, 30)),
                Chapter("w", "First job, Hyderabad", LocalDate.of(2018, 7, 2), LocalDate.of(2025, 6, 27)),
                Chapter("n", "Synacor", LocalDate.of(2025, 7, 2), null),
            ),
            people = listOf(
                Person("a", "Amma", Frequency.MONTHLY, nudge = true),
                Person("v", "Vijju", Frequency.WEEKLY),
                Person("r", "The school group", Frequency.YEARLY),
            ),
        )
    }

    fun story(theme: ThemeMode = ThemeMode.LIGHT, granularity: Granularity = Granularity.WEEKS): StoryModel {
        val snapshot = LifeCalculator.snapshot(config, today)
        return StoryModel.of(storySettings(theme), snapshot, LifeGrid.of(snapshot, granularity))
    }

    fun home(granularity: Granularity = Granularity.WEEKS, at: LocalDate = today): HomeModel {
        val snapshot = LifeCalculator.snapshot(config, at)
        val message = MessagePools.messageAt(at.atTime(9, 30), 7L, Surface.HOME)
        return HomeModel(
            config = config,
            snapshot = snapshot,
            grid = LifeGrid.of(snapshot, granularity),
            message = message,
            isFavourite = false,
            canPinWidget = true,
            story = story(granularity = granularity),
        )
    }
}
