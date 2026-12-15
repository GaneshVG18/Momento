package app.memento.ui.lines

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.memento.core.messages.Message
import app.memento.core.messages.MessageCategory
import app.memento.core.messages.MessageLibrary
import app.memento.ui.components.Label
import app.memento.ui.components.Rule
import app.memento.ui.components.ScreenHeader
import app.memento.ui.components.Segmented
import app.memento.ui.theme.LocalPalette
import app.memento.ui.theme.MementoType

private enum class Filter { ALL, SAVED }

/** Every line MEMENTO can show, by theme. Tap a line to save it; saved lines can fill the widget. */
@Composable
fun LinesScreen(
    favourites: Set<String>,
    onBack: () -> Unit,
    onToggle: (String) -> Unit,
    library: List<Message> = MessageLibrary.all,
) {
    val palette = LocalPalette.current
    var filter by rememberSaveable { mutableStateOf(Filter.ALL) }
    BackHandler(onBack = onBack)

    val shown = if (filter == Filter.SAVED) library.filter { it.id in favourites } else library
    val groups = MessageCategory.entries.mapNotNull { category ->
        shown.filter { it.category == category }.takeIf { it.isNotEmpty() }?.let { category to it }
    }
    val insets = WindowInsets.safeDrawing.asPaddingValues()

    LazyColumn(
        Modifier.fillMaxSize().background(palette.background),
        contentPadding = PaddingValues(
            start = 24.dp,
            end = 24.dp,
            top = insets.calculateTopPadding(),
            bottom = insets.calculateBottomPadding() + 48.dp,
        ),
    ) {
        item(key = "header") {
            ScreenHeader("Lines", onBack)
            Spacer(Modifier.height(16.dp))
            Text(
                "${library.size} lines, written for MEMENTO. Each day the home screen, the widget and your reminders pick from them. Tap a line to save it.",
                style = MementoType.body,
                color = palette.inkMuted,
            )
            Spacer(Modifier.height(24.dp))
            Segmented(
                options = Filter.entries,
                selected = filter,
                label = { if (it == Filter.ALL) "All" else "Saved · ${favourites.size}" },
                onSelect = { filter = it },
            )
        }
        if (groups.isEmpty()) {
            item(key = "empty") {
                Spacer(Modifier.height(48.dp))
                Text(
                    "Nothing saved yet. Tap a line you'd like to see again and it will collect here.",
                    style = MementoType.quote,
                    color = palette.ink,
                )
            }
        }
        groups.forEach { (category, messages) ->
            item(key = "h-${category.name}") {
                Spacer(Modifier.height(40.dp))
                Label("${category.title} · ${messages.size}")
                Spacer(Modifier.height(12.dp))
                Rule()
            }
            items(messages, key = { it.id }) { message ->
                LineRow(message, saved = message.id in favourites, onToggle = { onToggle(message.id) })
                Rule()
            }
        }
    }
}

@Composable
private fun LineRow(message: Message, saved: Boolean, onToggle: () -> Unit) {
    val palette = LocalPalette.current
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .toggleable(value = saved, role = Role.Checkbox, onValueChange = { onToggle() })
            .semantics { stateDescription = if (saved) "Saved" else "Not saved" }
            .padding(vertical = 16.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(message.text, style = MementoType.body, color = palette.ink, modifier = Modifier.weight(1f))
        Box(Modifier.padding(top = 7.dp).size(10.dp)) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(if (saved) palette.accent else Color.Transparent, CircleShape)
                    .border(1.dp, if (saved) palette.accent else palette.inkFaint, CircleShape),
            )
        }
    }
}
