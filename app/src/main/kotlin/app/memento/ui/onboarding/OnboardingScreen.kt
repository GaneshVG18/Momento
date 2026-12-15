package app.memento.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.memento.core.life.ConfigProblem
import app.memento.core.life.LifeConfig
import app.memento.core.life.problems
import app.memento.ui.components.Label
import app.memento.ui.components.MementoButton
import app.memento.ui.components.SwitchRow
import app.memento.ui.components.Wordmark
import app.memento.ui.dots.DotMatrixText
import app.memento.ui.theme.LocalPalette
import app.memento.ui.theme.MementoType
import java.time.LocalDate
import app.memento.ui.theme.LocalMotion
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Animatable

enum class OnboardingStep { WELCOME, BIRTH, HORIZON }

private val DateInputSaver: Saver<DateInput, Any> = listSaver(
    save = { listOf(it.day, it.month, it.year) },
    restore = { DateInput(it[0], it[1], it[2]) },
)

/**
 * First run, and also the editor for life details later ([existing] set, [onCancel] given).
 * Three calm steps: a welcome, the birth date, and the horizon.
 */
@Composable
fun OnboardingScreen(
    today: LocalDate,
    onDone: (LifeConfig) -> Unit,
    existing: LifeConfig? = null,
    onCancel: (() -> Unit)? = null,
    startAt: OnboardingStep = if (existing == null) OnboardingStep.WELCOME else OnboardingStep.BIRTH,
) {
    val palette = LocalPalette.current
    var step by rememberSaveable { mutableStateOf(startAt) }
    var birth by rememberSaveable(stateSaver = DateInputSaver) { mutableStateOf(DateInput.of(existing?.birthDate)) }
    var lifespan by rememberSaveable { mutableIntStateOf(existing?.lifespanYears ?: LifeConfig.SUGGESTED_LIFESPAN_YEARS) }
    var useTarget by rememberSaveable { mutableStateOf(existing?.customTargetDate != null) }
    var target by rememberSaveable(stateSaver = DateInputSaver) { mutableStateOf(DateInput.of(existing?.customTargetDate)) }

    val first = if (existing == null) OnboardingStep.WELCOME else OnboardingStep.BIRTH
    BackHandler(enabled = step != first || onCancel != null) {
        when {
            step == OnboardingStep.HORIZON -> step = OnboardingStep.BIRTH
            step == OnboardingStep.BIRTH && first == OnboardingStep.WELCOME -> step = OnboardingStep.WELCOME
            else -> onCancel?.invoke()
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(palette.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
    ) {
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
            Wordmark(Modifier.weight(1f))
            if (onCancel != null) {
                Box(Modifier.heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onCancel), contentAlignment = Alignment.Center) {
                    Label("Cancel", color = palette.ink)
                }
            } else if (step != OnboardingStep.WELCOME) {
                Label(if (step == OnboardingStep.BIRTH) "1 / 2" else "2 / 2")
            }
        }
        AnimatedContent(
            targetState = step,
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(120)) },
            label = "onboarding",
        ) { current ->
            Column {
                when (current) {
                    OnboardingStep.WELCOME -> Welcome(onBegin = { step = OnboardingStep.BIRTH })
                    OnboardingStep.BIRTH -> BirthStep(
                        input = birth,
                        onInput = { birth = it },
                        today = today,
                        onNext = { step = OnboardingStep.HORIZON },
                    )
                    OnboardingStep.HORIZON -> HorizonStep(
                        birth = birth.toDate(),
                        lifespan = lifespan,
                        onLifespan = { lifespan = it },
                        useTarget = useTarget,
                        onUseTarget = { useTarget = it },
                        target = target,
                        onTarget = { target = it },
                        today = today,
                        confirmText = if (existing == null) "Begin" else "Save",
                        onConfirm = onDone,
                    )
                }
            }
        }
    }
}

@Composable
private fun Welcome(onBegin: () -> Unit) {
    val palette = LocalPalette.current
    // A poster: the wordmark large at the top, the words and the button low, where a thumb is.
    val screen = LocalConfiguration.current.screenHeightDp.dp
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val pitch = (maxWidth / 41).coerceAtMost(10.dp)
        Column(Modifier.fillMaxWidth().heightIn(min = screen - 140.dp)) {
            Spacer(Modifier.height(40.dp))
            DotMatrixText(
                "MEMENTO",
                pitch = pitch,
                color = palette.ink,
                ghost = palette.ink.copy(alpha = 0.09f),
                reveal = true,
            )
            Spacer(Modifier.height(16.dp))
            Label("A count, not a countdown")
            Spacer(Modifier.height(40.dp))
            Spacer(Modifier.weight(1f))
            YearField(Modifier.fillMaxWidth())
            Spacer(Modifier.height(12.dp))
            Label("Eighty years, a dot for each", color = palette.inkFaint)
            Spacer(Modifier.height(40.dp))
            Spacer(Modifier.weight(1f))
            Text("You are alive.", style = MementoType.display, color = palette.ink, modifier = Modifier.semantics { heading() })
            Spacer(Modifier.height(16.dp))
            Text(
                "A quiet count of the time you have had, and the time still open to you. On your home screen, every day.",
                style = MementoType.body,
                color = palette.inkMuted,
            )
            Spacer(Modifier.height(28.dp))
            Label("No account. No internet. Nothing leaves this phone.", color = palette.inkFaint)
            Spacer(Modifier.height(32.dp))
            MementoButton("Begin", onBegin, Modifier.fillMaxWidth())
            Spacer(Modifier.height(24.dp))
        }
    }
}

/**
 * Eighty quiet dots, twenty to a row with a pause at each decade: the shape of a life before
 * it has a date. The dots fade in one after another when motion is on.
 */
@Composable
private fun YearField(modifier: Modifier) {
    val palette = LocalPalette.current
    val animate = LocalMotion.current
    val progress = remember { Animatable(if (animate) 0f else 1f) }
    if (animate) {
        LaunchedEffect(Unit) { progress.animateTo(1f, tween(durationMillis = 1600, delayMillis = 500, easing = LinearOutSlowInEasing)) }
    }
    BoxWithConstraints(modifier) {
        val columns = 20
        val pitch = maxWidth / (columns + 0.9f)
        Canvas(Modifier.fillMaxWidth().height(pitch * 4).clearAndSetSemantics { }) {
            val p = size.width / (columns + 0.9f)
            val r = p * 0.5f / 2f
            val shown = progress.value * 80f
            for (i in 0 until 80) {
                val col = i % columns
                val row = i / columns
                val cx = (col + if (col >= 10) 0.9f else 0f) * p + p / 2f
                val cy = row * p + p / 2f
                val a = (shown - i).coerceIn(0f, 1f)
                if (a > 0f) drawCircle(palette.ink, r, Offset(cx, cy), alpha = a * 0.22f)
            }
        }
    }
}

@Composable
private fun BirthStep(input: DateInput, onInput: (DateInput) -> Unit, today: LocalDate, onNext: () -> Unit) {
    val palette = LocalPalette.current
    val date = input.toDate()
    val error = when {
        !input.isComplete -> null
        date == null -> "That date doesn't exist."
        date.isAfter(today) -> "That's in the future."
        date.isBefore(today.minusYears(LifeConfig.MAX_AGE_YEARS)) -> "That's more than ${LifeConfig.MAX_AGE_YEARS} years ago."
        else -> null
    }
    val valid = date != null && error == null
    Spacer(Modifier.height(48.dp))
    Label("Birth date")
    Spacer(Modifier.height(12.dp))
    Text("When were you born?", style = MementoType.title, color = palette.ink, modifier = Modifier.semantics { heading() })
    Spacer(Modifier.height(32.dp))
    DateField(input, onInput, onDone = { if (valid) onNext() })
    Spacer(Modifier.height(16.dp))
    Text(
        error ?: "Day, month, year. Used only to count from.",
        style = MementoType.bodySmall,
        color = if (error != null) palette.accent else palette.inkMuted,
    )
    Spacer(Modifier.height(48.dp))
    MementoButton("Next", onNext, Modifier.fillMaxWidth(), enabled = valid)
    Spacer(Modifier.height(24.dp))
}

@Composable
private fun HorizonStep(
    birth: LocalDate?,
    lifespan: Int,
    onLifespan: (Int) -> Unit,
    useTarget: Boolean,
    onUseTarget: (Boolean) -> Unit,
    target: DateInput,
    onTarget: (DateInput) -> Unit,
    today: LocalDate,
    confirmText: String,
    onConfirm: (LifeConfig) -> Unit,
) {
    val palette = LocalPalette.current
    val targetDate = if (useTarget) target.toDate() else null
    val config = birth?.let { LifeConfig(it, lifespan, targetDate) }
    val problems = when {
        config == null -> setOf(ConfigProblem.BIRTH_DATE_IN_FUTURE)
        useTarget && targetDate == null -> emptySet()
        else -> config.problems(today)
    }
    val error = when {
        useTarget && target.isComplete && targetDate == null -> "That date doesn't exist."
        ConfigProblem.HORIZON_NOT_AFTER_BIRTH in problems -> "Pick a date after your birth date."
        ConfigProblem.HORIZON_TOO_FAR in problems -> "Pick a date within ${LifeConfig.MAX_AGE_YEARS} years of your birth."
        ConfigProblem.LIFESPAN_OUT_OF_RANGE in problems -> "Choose between ${LifeConfig.MIN_LIFESPAN_YEARS} and ${LifeConfig.MAX_LIFESPAN_YEARS} years."
        else -> null
    }
    val valid = config != null && problems.isEmpty() && (!useTarget || targetDate != null)

    Spacer(Modifier.height(48.dp))
    Label("Horizon")
    Spacer(Modifier.height(12.dp))
    Text("How many years should your grid hold?", style = MementoType.title, color = palette.ink, modifier = Modifier.semantics { heading() })
    Spacer(Modifier.height(12.dp))
    Text(
        "A horizon, not a prediction. Nobody knows their number. ${LifeConfig.SUGGESTED_LIFESPAN_YEARS} is a common choice, and you can change it any time.",
        style = MementoType.bodySmall,
        color = palette.inkMuted,
    )
    Spacer(Modifier.height(32.dp))
    if (!useTarget) {
        Stepper(
            value = lifespan,
            onValue = onLifespan,
            range = LifeConfig.MIN_LIFESPAN_YEARS..LifeConfig.MAX_LIFESPAN_YEARS,
            unit = "years",
        )
    }
    Spacer(Modifier.height(16.dp))
    SwitchRow(
        title = "Use a date instead",
        detail = "For a grid that runs to a date you choose.",
        checked = useTarget,
        onCheckedChange = onUseTarget,
    )
    if (useTarget) {
        Spacer(Modifier.height(16.dp))
        DateField(target, onTarget)
    }
    Spacer(Modifier.height(16.dp))
    if (error != null) Text(error, style = MementoType.bodySmall, color = palette.accent)
    Spacer(Modifier.height(40.dp))
    MementoButton(confirmText, { if (config != null) onConfirm(config) }, Modifier.fillMaxWidth(), enabled = valid)
    Spacer(Modifier.height(24.dp))
}

@Composable
private fun Stepper(value: Int, onValue: (Int) -> Unit, range: IntRange, unit: String) {
    val palette = LocalPalette.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
        StepButton("−", "Fewer $unit", enabled = value > range.first) { onValue((value - 1).coerceIn(range)) }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            DotMatrixText(value.toString(), pitch = 7.dp, color = palette.ink, contentDescription = "$value $unit")
            Spacer(Modifier.height(8.dp))
            Label(unit)
        }
        StepButton("+", "More $unit", enabled = value < range.last) { onValue((value + 1).coerceIn(range)) }
    }
}

@Composable
private fun StepButton(symbol: String, description: String, enabled: Boolean, onClick: () -> Unit) {
    val palette = LocalPalette.current
    Box(
        Modifier
            .size(56.dp)
            .border(1.dp, if (enabled) palette.ink else palette.rule, RoundedCornerShape(2.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Text(symbol, style = MementoType.title, color = if (enabled) palette.ink else palette.rule, textAlign = TextAlign.Center)
    }
}

