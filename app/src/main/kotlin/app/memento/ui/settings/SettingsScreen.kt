package app.memento.ui.settings

import androidx.activity.compose.BackHandler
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.memento.core.format.LifeFormat
import app.memento.core.life.Granularity
import app.memento.core.settings.Accent
import app.memento.core.settings.MementoSettings
import app.memento.core.settings.ThemeMode
import app.memento.ui.components.ButtonKind
import app.memento.ui.components.Label
import app.memento.ui.components.MementoButton
import app.memento.ui.components.Rule
import app.memento.ui.components.Segmented
import app.memento.ui.components.SwitchRow
import app.memento.ui.home.horizonPhrase
import app.memento.ui.theme.LocalPalette
import app.memento.ui.theme.MementoType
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
) {
    val palette = LocalPalette.current
    var confirmReset by rememberSaveable { mutableStateOf(false) }
    BackHandler(onBack = onBack)

    Column(
        Modifier
            .fillMaxSize()
            .background(palette.background)
            .verticalScroll(rememberScrollState())
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 24.dp),
    ) {
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onBack), contentAlignment = Alignment.Center) {
                Label("← Back", color = palette.ink)
            }
        }
        Spacer(Modifier.height(24.dp))
        Text("Settings", style = MementoType.display, color = palette.ink, modifier = Modifier.semantics { heading() })

        Section("Your life")
        val life = settings.life
        if (life != null) {
            Value("Born", life.birthDate.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG)))
            Value("Horizon", horizonPhrase(life).replaceFirstChar { it.uppercase() })
        }
        Spacer(Modifier.height(16.dp))
        MementoButton("Edit", onEditLife, Modifier.fillMaxWidth(), kind = ButtonKind.Secondary)

        Section("Appearance")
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

        Section("Widget")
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

        Section("Privacy")
        Text(
            "MEMENTO has no account and no internet permission. Your birth date and settings are stored only on this phone and are never sent anywhere.",
            style = MementoType.body,
            color = palette.ink,
        )
        Spacer(Modifier.height(24.dp))
        MementoButton("Erase everything", { confirmReset = true }, Modifier.fillMaxWidth(), kind = ButtonKind.Secondary)

        Section("About")
        Value("Version", versionName)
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
            text = { Text("Your birth date, horizon, saved lines and settings will be removed from this phone. This can't be undone.", style = MementoType.body) },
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

@Composable
private fun Section(title: String) {
    Spacer(Modifier.height(48.dp))
    Label(title, Modifier.semantics { heading() })
    Spacer(Modifier.height(12.dp))
    Rule()
    Spacer(Modifier.height(16.dp))
}

@Composable
private fun Value(label: String, value: String) {
    val palette = LocalPalette.current
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MementoType.body, color = palette.inkMuted, modifier = Modifier.weight(1f))
        Text(value, style = MementoType.body, color = palette.ink)
    }
}
