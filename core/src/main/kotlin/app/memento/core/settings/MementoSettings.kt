package app.memento.core.settings

import app.memento.core.life.Granularity
import app.memento.core.life.LifeConfig
import app.memento.core.schedule.QuietHours
import app.memento.core.schedule.ReminderKind
import app.memento.core.schedule.ReminderSlot

enum class ThemeMode { SYSTEM, LIGHT, DARK, BLACK }

/** The one optional accent colour. [MONO] removes colour entirely. */
enum class Accent { SIGNAL, MONO }

/**
 * Everything the person can configure. Stored locally only (DataStore on Android).
 * Defaults describe a fresh install.
 */
data class MementoSettings(
    val life: LifeConfig? = null,
    val granularity: Granularity = Granularity.WEEKS,
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val accent: Accent = Accent.SIGNAL,
    /** Master switch for reminders. Off until the person opts in. */
    val notificationsEnabled: Boolean = false,
    val slots: Map<ReminderKind, ReminderSlot> = ReminderKind.entries.associateWith { ReminderSlot.default(it) },
    val quietHours: QuietHours = QuietHours(),
    /** Minutes for the "Later" action on a reminder. 0 hides the action. */
    val snoozeMinutes: Int = 60,
    val favourites: Set<String> = emptySet(),
    /** When true the widget only rotates through favourites (falls back to all if none). */
    val widgetFavouritesOnly: Boolean = false,
    /** Random per install, so message order differs between people. */
    val installSalt: Long = 0L,
) {
    fun slot(kind: ReminderKind): ReminderSlot = slots[kind] ?: ReminderSlot.default(kind)

    companion object {
        val SNOOZE_CHOICES = listOf(0, 15, 30, 60, 120)
    }
}
