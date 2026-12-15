package app.memento.ui.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.memento.ui.components.Label
import app.memento.ui.components.Rule
import app.memento.ui.theme.LocalPalette
import app.memento.ui.theme.MementoType
import java.time.LocalDate

/** A date being typed. Kept as text so half-typed input survives rotation and process death. */
@Immutable
data class DateInput(val day: String = "", val month: String = "", val year: String = "") {
    val isComplete: Boolean get() = day.isNotEmpty() && month.isNotEmpty() && year.length == 4

    /** The date, or null if incomplete or impossible (31 February). */
    fun toDate(): LocalDate? = if (!isComplete) null else runCatching {
        LocalDate.of(year.toInt(), month.toInt(), day.toInt())
    }.getOrNull()

    companion object {
        fun of(date: LocalDate?) = if (date == null) DateInput() else DateInput(
            day = date.dayOfMonth.toString().padStart(2, '0'),
            month = date.monthValue.toString().padStart(2, '0'),
            year = date.year.toString(),
        )
    }
}

/**
 * Day / month / year typed with the number pad. Typing is faster and more precise than
 * scrolling a calendar back thirty years, and it works with any font size.
 */
@Composable
fun DateField(
    value: DateInput,
    onValueChange: (DateInput) -> Unit,
    modifier: Modifier = Modifier,
    onDone: () -> Unit = {},
) {
    val focus = LocalFocusManager.current
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Part("Day", value.day, 2, 64.dp, ImeAction.Next, { focus.moveFocus(FocusDirection.Next) }) {
            onValueChange(value.copy(day = it))
            if (it.length == 2) focus.moveFocus(FocusDirection.Next)
        }
        Part("Month", value.month, 2, 64.dp, ImeAction.Next, { focus.moveFocus(FocusDirection.Next) }) {
            onValueChange(value.copy(month = it))
            if (it.length == 2) focus.moveFocus(FocusDirection.Next)
        }
        Part("Year", value.year, 4, 112.dp, ImeAction.Done, onDone) { onValueChange(value.copy(year = it)) }
    }
}

@Composable
private fun Part(
    label: String,
    text: String,
    maxLength: Int,
    width: Dp,
    imeAction: ImeAction,
    onIme: () -> Unit,
    onChange: (String) -> Unit,
) {
    val palette = LocalPalette.current
    Column(Modifier.width(width)) {
        Label(label)
        Spacer(Modifier.height(8.dp))
        BasicTextField(
            value = text,
            onValueChange = { raw -> onChange(raw.filter(Char::isDigit).take(maxLength)) },
            singleLine = true,
            textStyle = MementoType.figureLarge.copy(color = palette.ink),
            cursorBrush = SolidColor(palette.accent),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = imeAction),
            keyboardActions = KeyboardActions(onAny = { onIme() }),
            modifier = Modifier.semantics { contentDescription = label },
            decorationBox = { inner ->
                Column {
                    androidx.compose.foundation.layout.Box {
                        if (text.isEmpty()) {
                            androidx.compose.material3.Text("0".repeat(maxLength), style = MementoType.figureLarge, color = palette.rule)
                        }
                        inner()
                    }
                    Spacer(Modifier.height(6.dp))
                    Rule()
                }
            },
        )
    }
}

