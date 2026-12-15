package app.memento.ui.reminders

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.memento.core.schedule.QuietHours
import app.memento.core.schedule.ReminderKind
import app.memento.core.schedule.ReminderSlot
import app.memento.core.settings.MementoSettings
import app.memento.notify.Reminders
import app.memento.ui.components.ButtonKind
import app.memento.ui.components.Label
import app.memento.ui.components.MementoButton
import app.memento.ui.components.Rule
import app.memento.ui.components.ScreenHeader
import app.memento.ui.components.SectionHeader
import app.memento.ui.components.Segmented
import app.memento.ui.components.SwitchRow
import app.memento.ui.theme.LocalPalette
import app.memento.ui.theme.MementoType
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale

fun kindName(kind: ReminderKind): String = when (kind) {
    ReminderKind.MORNING -> "Morning"
    ReminderKind.EVENING -> "Evening"
    ReminderKind.LATE_NIGHT -> "Late night"
}

fun formatTime(time: LocalTime, is24Hour: Boolean): String =
    time.format(DateTimeFormatter.ofPattern(if (is24Hour) "HH:mm" else "h:mm a", Locale.getDefault()))

/** "Every day", "Weekdays", "Weekends", "Mon, Wed, Fri" or "No days". */
fun daysPhrase(days: Set<DayOfWeek>, locale: Locale = Locale.getDefault()): String {
    val weekend = setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)
    return when {
        days.size == 7 -> "Every day"
        days.isEmpty() -> "No days"
        days == DayOfWeek.entries.toSet() - weekend -> "Weekdays"
        days == weekend -> "Weekends"
        else -> orderedWeek(locale).filter { it in days }.joinToString(", ") { it.getDisplayName(TextStyle.SHORT, locale) }
    }
}

private fun orderedWeek(locale: Locale): List<DayOfWeek> {
    val first = WeekFields.of(locale).firstDayOfWeek
    return (0L until 7L).map { first.plus(it) }
}

private enum class TimeTarget { SLOT, QUIET_START, QUIET_END }

private data class PickerRequest(val target: TimeTarget, val kind: ReminderKind?, val time: LocalTime)

@Composable
fun RemindersScreen(
    settings: MementoSettings,
    onBack: () -> Unit,
    onUpdate: ((MementoSettings) -> MementoSettings) -> Unit,
    onSample: (ReminderKind) -> Unit,
) {
    val palette = LocalPalette.current
    val context = LocalContext.current
    val is24Hour = DateFormat.is24HourFormat(context)
    BackHandler(onBack = onBack)

    var canPost by remember { mutableStateOf(Reminders.canPost(context)) }
    var askedAndDenied by rememberSaveable { mutableStateOf(false) }
    var picker by remember { mutableStateOf<PickerRequest?>(null) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { canPost = Reminders.canPost(context) }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        canPost = Reminders.canPost(context)
        if (granted) onUpdate { it.copy(notificationsEnabled = true) } else askedAndDenied = true
    }

    fun turnOn() {
        val needsAsk = Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        if (needsAsk && !askedAndDenied) {
            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            onUpdate { it.copy(notificationsEnabled = true) }
        }
    }

    fun openSystemSettings() {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    fun updateSlot(kind: ReminderKind, change: (ReminderSlot) -> ReminderSlot) =
        onUpdate { s -> s.copy(slots = s.slots + (kind to change(s.slot(kind)))) }

    val on = settings.notificationsEnabled
    val blocked = on && !canPost

    Column(
        Modifier
            .fillMaxSize()
            .background(palette.background)
            .verticalScroll(rememberScrollState())
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 24.dp),
    ) {
        ScreenHeader("Reminders", onBack)
        Spacer(Modifier.height(16.dp))
        Text(
            "A line at the times you choose. One in the morning, one in the evening, and a quiet one for late nights if you want it.",
            style = MementoType.body,
            color = palette.inkMuted,
        )
        Spacer(Modifier.height(24.dp))
        Rule()
        SwitchRow(
            title = "Send reminders",
            detail = if (on) "On" else "Off",
            checked = on,
            onCheckedChange = { wanted -> if (wanted) turnOn() else onUpdate { it.copy(notificationsEnabled = false) } },
        )
        Rule()

        if (blocked || (askedAndDenied && !on)) {
            Spacer(Modifier.height(16.dp))
            Text(
                "Android is blocking MEMENTO's notifications, so nothing will arrive. You can allow them in Android's settings.",
                style = MementoType.body,
                color = palette.accent,
            )
            Spacer(Modifier.height(12.dp))
            MementoButton("Open Android settings", ::openSystemSettings, Modifier.fillMaxWidth(), kind = ButtonKind.Secondary)
        }

        Column(Modifier.alpha(if (on) 1f else 0.45f)) {
            SectionHeader("When")
            ReminderKind.entries.forEachIndexed { index, kind ->
                val slot = settings.slot(kind)
                SwitchRow(
                    title = kindName(kind),
                    detail = slotDetail(kind, slot, settings.quietHours, is24Hour),
                    checked = slot.enabled,
                    onCheckedChange = { enabled -> updateSlot(kind) { it.copy(enabled = enabled) } },
                )
                if (slot.enabled) {
                    TimeField(
                        label = "Time",
                        time = slot.time,
                        is24Hour = is24Hour,
                        onClick = { picker = PickerRequest(TimeTarget.SLOT, kind, slot.time) },
                    )
                    Spacer(Modifier.height(12.dp))
                    DaysRow(slot.days) { days -> updateSlot(kind) { it.copy(days = days) } }
                    Spacer(Modifier.height(20.dp))
                }
                if (index != ReminderKind.entries.lastIndex) Rule()
            }

            SectionHeader("Quiet hours")
            SwitchRow(
                title = "Quiet hours",
                detail = "Nothing is sent in this window, not even a postponed line.",
                checked = settings.quietHours.enabled,
                onCheckedChange = { enabled -> onUpdate { it.copy(quietHours = it.quietHours.copy(enabled = enabled)) } },
            )
            if (settings.quietHours.enabled) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TimeField(
                        label = "From",
                        time = settings.quietHours.start,
                        is24Hour = is24Hour,
                        modifier = Modifier.weight(1f),
                        onClick = { picker = PickerRequest(TimeTarget.QUIET_START, null, settings.quietHours.start) },
                    )
                    TimeField(
                        label = "Until",
                        time = settings.quietHours.end,
                        is24Hour = is24Hour,
                        modifier = Modifier.weight(1f),
                        onClick = { picker = PickerRequest(TimeTarget.QUIET_END, null, settings.quietHours.end) },
                    )
                }
            }

            SectionHeader("Later")
            Text(
                "The Later button on a reminder brings the same line back after",
                style = MementoType.body,
                color = palette.ink,
            )
            Spacer(Modifier.height(12.dp))
            Segmented(
                options = MementoSettings.SNOOZE_CHOICES,
                selected = settings.snoozeMinutes,
                label = { m -> when { m == 0 -> "Off"; m < 60 -> "${m}m"; else -> "${m / 60}h" } },
                onSelect = { m -> onUpdate { it.copy(snoozeMinutes = m) } },
            )

            SectionHeader("See one")
            MementoButton(
                "Show a reminder now",
                { onSample(kindForNow(LocalTime.now())) },
                Modifier.fillMaxWidth(),
                kind = ButtonKind.Secondary,
                enabled = on && canPost,
            )
            Spacer(Modifier.height(16.dp))
            Text(
                "To save battery, Android may deliver a reminder a few minutes after its time. MEMENTO doesn't ask for exact alarms. After a restart or a change of time zone, reminders are set again on their own.",
                style = MementoType.bodySmall,
                color = palette.inkMuted,
            )
        }
        Spacer(Modifier.height(48.dp))
    }

    picker?.let { request ->
        TimeDialog(
            initial = request.time,
            is24Hour = is24Hour,
            onDismiss = { picker = null },
            onConfirm = { time ->
                picker = null
                when (request.target) {
                    TimeTarget.SLOT -> request.kind?.let { kind -> updateSlot(kind) { it.copy(time = time) } }
                    TimeTarget.QUIET_START -> onUpdate { it.copy(quietHours = it.quietHours.copy(start = time)) }
                    TimeTarget.QUIET_END -> onUpdate { it.copy(quietHours = it.quietHours.copy(end = time)) }
                }
            },
        )
    }
}

/** The reminder that fits the current hour, for the preview button. */
internal fun kindForNow(time: LocalTime): ReminderKind = when (time.hour) {
    in 5..11 -> ReminderKind.MORNING
    in 12..21 -> ReminderKind.EVENING
    else -> ReminderKind.LATE_NIGHT
}

private fun slotDetail(kind: ReminderKind, slot: ReminderSlot, quiet: QuietHours, is24Hour: Boolean): String = when {
    !slot.enabled && kind == ReminderKind.LATE_NIGHT -> "Off. For the nights you can't sleep. Silent."
    !slot.enabled -> "Off"
    slot.days.isEmpty() -> "No days chosen, so it won't be sent"
    slot.time in quiet -> "Inside quiet hours, so it won't be sent"
    else -> "${formatTime(slot.time, is24Hour)} · ${daysPhrase(slot.days)}"
}

/** A tappable time, drawn as a large monospaced figure under a small label. */
@Composable
private fun TimeField(
    label: String,
    time: LocalTime,
    is24Hour: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalPalette.current
    val shown = formatTime(time, is24Hour)
    Column(
        modifier
            .fillMaxWidth()
            .border(1.dp, palette.inkFaint, RoundedCornerShape(2.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "$label $shown. Change" }
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Label(label)
        Spacer(Modifier.height(6.dp))
        Text(shown, style = MementoType.figure, color = palette.ink)
    }
}

/** Seven square toggles, one per weekday, in the locale's week order. */
@Composable
private fun DaysRow(days: Set<DayOfWeek>, onChange: (Set<DayOfWeek>) -> Unit) {
    val palette = LocalPalette.current
    val locale = Locale.getDefault()
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        orderedWeek(locale).forEach { day ->
            val selected = day in days
            Box(
                Modifier
                    .weight(1f)
                    .aspectRatio(1f)
                    .heightIn(min = 40.dp)
                    .background(if (selected) palette.ink else Color.Transparent, RoundedCornerShape(2.dp))
                    .border(1.dp, if (selected) palette.ink else palette.inkFaint, RoundedCornerShape(2.dp))
                    .toggleable(
                        value = selected,
                        role = Role.Checkbox,
                        onValueChange = { onChange(if (it) days + day else days - day) },
                    )
                    .semantics { contentDescription = day.getDisplayName(TextStyle.FULL, locale) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    day.getDisplayName(TextStyle.NARROW, locale),
                    style = MementoType.label,
                    color = if (selected) palette.background else palette.ink,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeDialog(
    initial: LocalTime,
    is24Hour: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (LocalTime) -> Unit,
) {
    val palette = LocalPalette.current
    val state = rememberTimePickerState(initialHour = initial.hour, initialMinute = initial.minute, is24Hour = is24Hour)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.raised,
        text = {
            TimePicker(
                state = state,
                colors = TimePickerDefaults.colors(
                    clockDialColor = palette.background,
                    clockDialSelectedContentColor = palette.background,
                    clockDialUnselectedContentColor = palette.ink,
                    selectorColor = palette.ink,
                    containerColor = palette.raised,
                    timeSelectorSelectedContainerColor = palette.ink,
                    timeSelectorUnselectedContainerColor = palette.background,
                    timeSelectorSelectedContentColor = palette.background,
                    timeSelectorUnselectedContentColor = palette.ink,
                    periodSelectorBorderColor = palette.inkFaint,
                    periodSelectorSelectedContainerColor = palette.ink,
                    periodSelectorUnselectedContainerColor = Color.Transparent,
                    periodSelectorSelectedContentColor = palette.background,
                    periodSelectorUnselectedContentColor = palette.ink,
                ),
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(LocalTime.of(state.hour, state.minute)) }) { Label("Set", color = palette.ink) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Label("Cancel", color = palette.inkMuted) }
        },
    )
}
