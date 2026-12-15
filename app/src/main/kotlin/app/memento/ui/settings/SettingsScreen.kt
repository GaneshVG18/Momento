package app.memento.ui.settings

import android.net.Uri
import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.memento.core.format.LifeFormat
import app.memento.core.life.Granularity
import app.memento.core.messages.MessageLibrary
import app.memento.core.schedule.ReminderKind
import app.memento.ui.reminders.formatTime
import app.memento.ui.reminders.kindName
import app.memento.core.settings.Accent
import app.memento.core.settings.MementoSettings
import app.memento.core.settings.ThemeMode
import app.memento.ui.components.ButtonKind
import app.memento.ui.components.Label
import app.memento.ui.components.MementoButton
import app.memento.ui.components.Rule
import app.memento.ui.components.Segmented
import app.memento.ui.components.SwitchRow
import app.memento.ui.components.SectionHeader
import app.memento.ui.components.ValueRow
import app.memento.ui.components.ScreenHeader
import app.memento.ui.components.NavRow
import app.memento.ui.home.horizonPhrase
import app.memento.ui.theme.LocalPalette
import app.memento.ui.theme.MementoType
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
fun SettingsScreen(
    settings: MementoSettings,
    versionName: String,
    onBack: () -> Unit,
    onEditLife: () -> Unit,
    onUpdate: ((MementoSettings) -> MementoSettings) -> Unit,
    onReset: () -> Unit,
    onOpenReminders: () -> Unit = {},
    onOpenLines: () -> Unit = {},
    onOpenChapters: () -> Unit = {},
    onOpenPeople: () -> Unit = {},
    onOpenWeeks: () -> Unit = {},
    onSetWallpaper: () -> Unit = {},
    onExport: (Uri) -> Unit = {},
    onRestore: (Uri) -> Unit = {},
    backupNote: String? = null,
) {
    val palette = LocalPalette.current
    var confirmReset by rememberSaveable { mutableStateOf(false) }
    val is24Hour = DateFormat.is24HourFormat(LocalContext.current)
    BackHandler(onBack = onBack)

    Column(
        Modifier
            .fillMaxSize()
            .background(palette.background)
            .verticalScroll(rememberScrollState())
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 24.dp),
    ) {
        ScreenHeader("Settings", onBack)

        SectionHeader("Your life")
        val life = settings.life
        if (life != null) {
            ValueRow("Born", life.birthDate.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG)))
            ValueRow("Horizon", horizonPhrase(life).replaceFirstChar { it.uppercase() })
        }
        Spacer(Modifier.height(16.dp))
        MementoButton("Edit", onEditLife, Modifier.fillMaxWidth(), kind = ButtonKind.Secondary)

        SectionHeader("Your story")
        NavRow(
            title = "Weeks written",
            detail = if (settings.weekNotes.isEmpty()) "None yet" else LifeFormat.plural(settings.weekNotes.size, "week"),
            onClick = onOpenWeeks,
        )
        Rule()
        NavRow(
            title = "Chapters",
            detail = if (settings.chapters.isEmpty()) "None yet" else LifeFormat.plural(settings.chapters.size, "chapter"),
            onClick = onOpenChapters,
        )
        Rule()
        NavRow(
            title = "Time together",
            detail = if (settings.people.isEmpty()) "Nobody added yet" else LifeFormat.plural(settings.people.size, "person").replace("persons", "people"),
            onClick = onOpenPeople,
        )

        SectionHeader("Lines and reminders")
        NavRow(
            title = "Reminders",
            detail = reminderSummary(settings, is24Hour),
            onClick = onOpenReminders,
        )
        Rule()
        NavRow(
            title = "Lines",
            detail = "${LifeFormat.plural(MessageLibrary.all.size, "line")}, ${settings.favourites.size} saved",
            onClick = onOpenLines,
        )

        SectionHeader("Appearance")
        Label("Theme")
        Spacer(Modifier.height(12.dp))
        Segmented(
            options = ThemeMode.entries,
            selected = settings.theme,
            label = { when (it) { ThemeMode.SYSTEM -> "Auto"; ThemeMode.LIGHT -> "Light"; ThemeMode.DARK -> "Dark"; ThemeMode.BLACK -> "Black" } },
            onSelect = { mode -> onUpdate { it.copy(theme = mode) } },
        )
        Spacer(Modifier.height(24.dp))
        Label("Accent")
        Spacer(Modifier.height(12.dp))
        Segmented(
            options = Accent.entries,
            selected = settings.accent,
            label = { if (it == Accent.SIGNAL) "Red" else "None" },
            onSelect = { a -> onUpdate { it.copy(accent = a) } },
        )
        Spacer(Modifier.height(24.dp))
        Label("Grid")
        Spacer(Modifier.height(12.dp))
        Segmented(
            options = Granularity.entries,
            selected = settings.granularity,
            label = { when (it) { Granularity.WEEKS -> "Weeks"; Granularity.MONTHS -> "Months"; Granularity.YEARS -> "Years" } },
            onSelect = { g -> onUpdate { it.copy(granularity = g) } },
        )
        Spacer(Modifier.height(8.dp))
        Text("The theme and accent apply to the widget too.", style = MementoType.bodySmall, color = palette.inkMuted)

        SectionHeader("Widget")
        SwitchRow(
            title = "Only saved lines",
            detail = if (settings.favourites.isEmpty()) "Save a line on the home screen first." else "${LifeFormat.plural(settings.favourites.size, "saved line")}.",
            checked = settings.widgetFavouritesOnly,
            onCheckedChange = { on -> onUpdate { it.copy(widgetFavouritesOnly = on) } },
        )
        Text(
            "The widget redraws when the day or the time of day changes, and right after you change something here. Android decides the exact moment, so it can be a few minutes late.",
            style = MementoType.bodySmall,
            color = palette.inkMuted,
        )

        SectionHeader("Wallpaper")
        Text(
            "Your weeks as the phone's wallpaper, in the theme above. It draws once when you look and moves on by itself each week, so it costs next to no battery.",
            style = MementoType.body,
            color = palette.ink,
        )
        Spacer(Modifier.height(16.dp))
        MementoButton("Set as wallpaper", onSetWallpaper, Modifier.fillMaxWidth(), kind = ButtonKind.Secondary)

        SectionHeader("Privacy")
        Text(
            "MEMENTO has no account and no internet permission. Your birth date and settings are stored only on this phone and are never sent anywhere.",
            style = MementoType.body,
            color = palette.ink,
        )
        Spacer(Modifier.height(24.dp))
        val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            if (uri != null) onExport(uri)
        }
        val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) onRestore(uri)
        }
        MementoButton(
            "Export a backup",
            { exportLauncher.launch("memento-backup-${LocalDate.now()}.json") },
            Modifier.fillMaxWidth(),
            kind = ButtonKind.Secondary,
        )
        Spacer(Modifier.height(12.dp))
        MementoButton(
            "Restore a backup",
            { restoreLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
            Modifier.fillMaxWidth(),
            kind = ButtonKind.Secondary,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            backupNote ?: "A backup is one small file with your dates, written weeks, chapters, people, saved lines and settings. You choose where it goes.",
            style = MementoType.bodySmall,
            color = palette.inkMuted,
        )
        Spacer(Modifier.height(24.dp))
        MementoButton("Erase everything", { confirmReset = true }, Modifier.fillMaxWidth(), kind = ButtonKind.Quiet)

        SectionHeader("About")
        ValueRow("Version", versionName)
        Text(
            "Type: Inter and JetBrains Mono, both under the SIL Open Font License 1.1. The dot-matrix figures are drawn by MEMENTO itself.",
            style = MementoType.bodySmall,
            color = palette.inkMuted,
        )
        Spacer(Modifier.height(48.dp))
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Erase everything?", style = MementoType.title) },
            text = { Text("Your birth date, horizon, written weeks, chapters, people, saved lines and settings will be removed from this phone. This can't be undone.", style = MementoType.body) },
            confirmButton = {
                TextButton(onClick = { confirmReset = false; onReset() }) { Label("Erase", color = palette.accent) }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false }) { Label("Keep", color = palette.ink) }
            },
            containerColor = palette.raised,
        )
    }
}

/** "Morning 8:00 and evening 19:30", or why nothing is sent. */
internal fun reminderSummary(settings: MementoSettings, is24Hour: Boolean = true): String {
    if (!settings.notificationsEnabled) return "Off"
    val on = ReminderKind.entries.filter { settings.slot(it).enabled }
    if (on.isEmpty()) return "On, but every reminder is switched off"
    return on.joinToString(", ") { "${kindName(it)} ${formatTime(settings.slot(it).time, is24Hour)}" }
}
