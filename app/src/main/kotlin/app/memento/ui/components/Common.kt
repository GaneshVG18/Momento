package app.memento.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.memento.ui.theme.LocalPalette
import app.memento.ui.theme.MementoType

/** Uppercase, tracked, monospaced. The voice of every heading in MEMENTO. */
@Composable
fun Label(text: String, modifier: Modifier = Modifier, color: Color = LocalPalette.current.inkMuted) {
    Text(text.uppercase(), modifier = modifier, style = MementoType.label, color = color)
}

/** The identity mark: a small accent dot followed by the wordmark. */
@Composable
fun Wordmark(modifier: Modifier = Modifier) {
    val palette = LocalPalette.current
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(7.dp).background(palette.accent, CircleShape))
        Spacer(Modifier.width(8.dp))
        Text("MEMENTO", style = MementoType.label, color = palette.ink)
    }
}

/** A hairline rule. */
@Composable
fun Rule(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(LocalPalette.current.rule))
}

/** A label over a figure, used in the home screen's stat grid. */
@Composable
fun Stat(label: String, value: String, modifier: Modifier = Modifier, valueColor: Color = LocalPalette.current.ink) {
    Column(modifier.padding(vertical = 16.dp)) {
        Label(label)
        Spacer(Modifier.height(8.dp))
        Text(value, style = MementoType.figure, color = valueColor)
    }
}

enum class ButtonKind { Primary, Secondary, Quiet }

/** Rectangular, flat, mono-labelled buttons. Minimum 48dp tall for touch. */
@Composable
fun MementoButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: ButtonKind = ButtonKind.Primary,
    enabled: Boolean = true,
) {
    val palette = LocalPalette.current
    val shape = RoundedCornerShape(2.dp)
    val (bg, fg, border) = when (kind) {
        ButtonKind.Primary -> Triple(palette.ink, palette.background, null)
        ButtonKind.Secondary -> Triple(Color.Transparent, palette.ink, BorderStroke(1.dp, palette.ink))
        ButtonKind.Quiet -> Triple(Color.Transparent, palette.inkMuted, null)
    }
    Box(
        modifier
            .heightIn(min = 52.dp)
            .then(if (border != null) Modifier.border(border, shape) else Modifier)
            .background(if (enabled) bg else bg.copy(alpha = bg.alpha * 0.25f), shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text.uppercase(),
            style = MementoType.button,
            color = if (enabled) fg else fg.copy(alpha = 0.4f),
            textAlign = TextAlign.Center,
        )
    }
}

/** A row of mutually exclusive options, drawn as a segmented rule. */
@Composable
fun <T> Segmented(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalPalette.current
    Row(
        modifier
            .fillMaxWidth()
            .border(1.dp, palette.inkFaint, RoundedCornerShape(2.dp)),
    ) {
        options.forEachIndexed { index, option ->
            val isSelected = option == selected
            Box(
                Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .background(if (isSelected) palette.ink else Color.Transparent)
                    .selectable(selected = isSelected, role = Role.RadioButton, onClick = { onSelect(option) }),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label(option).uppercase(),
                    style = MementoType.label,
                    color = if (isSelected) palette.background else palette.ink,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 12.dp),
                )
            }
            if (index != options.lastIndex) Box(Modifier.width(1.dp).heightIn(min = 48.dp).background(palette.inkFaint))
        }
    }
}

/** A full-width row with a title, optional detail and a switch. The whole row toggles. */
@Composable
fun SwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    detail: String? = null,
) {
    val palette = LocalPalette.current
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .toggleable(
                value = checked,
                role = Role.Switch,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onValueChange = onCheckedChange,
            )
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MementoType.body, color = palette.ink)
            if (detail != null) Text(detail, style = MementoType.bodySmall, color = palette.inkMuted)
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = palette.background,
                checkedTrackColor = palette.ink,
                checkedBorderColor = palette.ink,
                uncheckedThumbColor = palette.inkMuted,
                uncheckedTrackColor = Color.Transparent,
                uncheckedBorderColor = palette.inkFaint,
            ),
        )
    }
}

/** A section title over a hairline, with generous space above. */
@Composable
fun SectionHeader(title: String) {
    Spacer(Modifier.height(48.dp))
    Label(title, Modifier.semantics { heading() })
    Spacer(Modifier.height(12.dp))
    Rule()
    Spacer(Modifier.height(16.dp))
}

/** A label on the left, its value on the right. */
@Composable
fun ValueRow(label: String, value: String) {
    val palette = LocalPalette.current
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MementoType.body, color = palette.inkMuted, modifier = Modifier.weight(1f))
        Text(value, style = MementoType.body, color = palette.ink)
    }
}

/** The back control and the large screen title shared by every inner screen. */
@Composable
fun ScreenHeader(title: String, onBack: () -> Unit) {
    val palette = LocalPalette.current
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            Label("← Back", color = palette.ink)
        }
    }
    Spacer(Modifier.height(24.dp))
    Text(title, style = MementoType.display, color = palette.ink, modifier = Modifier.semantics { heading() })
}

/** A row that opens another screen: title, optional detail, and an arrow. */
@Composable
fun NavRow(title: String, onClick: () -> Unit, detail: String? = null) {
    val palette = LocalPalette.current
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MementoType.body, color = palette.ink)
            if (detail != null) Text(detail, style = MementoType.bodySmall, color = palette.inkMuted)
        }
        Text("→", style = MementoType.body, color = palette.inkMuted)
    }
}
