@file:OptIn(ExperimentalGlanceApi::class)

package app.memento.widget

import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.ExperimentalGlanceApi
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.compose
import androidx.glance.appwidget.provideContent
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.memento.Fixtures
import app.memento.core.settings.MementoSettings
import app.memento.core.settings.ThemeMode
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDateTime

/** A widget with fixed data, so screenshots don't depend on the clock or stored settings. */
private class FixedWidget(val settings: MementoSettings, val now: LocalDateTime) : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent { WidgetBody(settings, now) }
    }
}

/**
 * Renders the real widget layout to RemoteViews (what the launcher receives), inflates it, and
 * saves a PNG. Rendered by Robolectric, not by a launcher, so launcher-specific rounding and
 * padding are not shown.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w440dp-h980dp-xxhdpi")
class WidgetScreenshotTest {

    private fun render(name: String, size: DpSize, settings: MementoSettings) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val views = runBlocking {
            FixedWidget(settings, Fixtures.now).compose(context, size = size)
        }
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val density = activity.resources.displayMetrics.density
                val frame = FrameLayout(activity)
                frame.setBackgroundColor(if (settings.theme == ThemeMode.LIGHT) 0xFFD9D7D0.toInt() else 0xFF2A2A2A.toInt())
                val pad = (12 * density).toInt()
                frame.setPadding(pad, pad, pad, pad)
                val child: View = views.apply(activity, frame)
                frame.addView(child, FrameLayout.LayoutParams((size.width.value * density).toInt(), (size.height.value * density).toInt()))
                activity.setContentView(frame, ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            }
            scenario.onActivity { activity ->
                (activity.findViewById<ViewGroup>(android.R.id.content).getChildAt(0))
                    .captureRoboImage("src/test/screenshots/widget_$name.png")
            }
        }
    }

    @Test fun smallDark() = render("small_dark", DpSize(160.dp, 160.dp), Fixtures.settings(ThemeMode.DARK))
    @Test fun smallLight() = render("small_light", DpSize(160.dp, 160.dp), Fixtures.settings(ThemeMode.LIGHT))
    @Test fun mediumDark() = render("medium_dark", DpSize(330.dp, 160.dp), Fixtures.settings(ThemeMode.DARK))
    @Test fun largeDark() = render("large_dark", DpSize(330.dp, 340.dp), Fixtures.settings(ThemeMode.DARK))
    @Test fun largeLight() = render("large_light", DpSize(330.dp, 340.dp), Fixtures.settings(ThemeMode.LIGHT))
    @Test fun tallBlack() = render("tall_black", DpSize(160.dp, 340.dp), Fixtures.settings(ThemeMode.BLACK))
    @Test fun notConfigured() = render("not_configured", DpSize(160.dp, 160.dp), MementoSettings(theme = ThemeMode.DARK))
}
