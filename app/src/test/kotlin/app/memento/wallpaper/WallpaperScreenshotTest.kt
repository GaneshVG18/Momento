package app.memento.wallpaper

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.memento.Fixtures
import app.memento.core.life.LifeCalculator
import app.memento.core.settings.ThemeMode
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Draws the wallpaper at the Nord 4's screen size (1240 x 2772 px) with the same code the live
 * wallpaper runs, and saves a PNG. Rendered by Robolectric, not on a phone.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class WallpaperScreenshotTest {

    private fun render(name: String, theme: ThemeMode, systemDark: Boolean = false) {
        val bitmap = Bitmap.createBitmap(1240, 2772, Bitmap.Config.ARGB_8888)
        val snapshot = LifeCalculator.snapshot(Fixtures.config, Fixtures.today)
        val frame = WallpaperFrame.of(Fixtures.storySettings(theme), snapshot, systemDark)
        val start = System.nanoTime()
        WeeksWallpaperArt.draw(Canvas(bitmap), bitmap.width, bitmap.height, frame, null)
        val millis = (System.nanoTime() - start) / 1_000_000
        // Generous bound for a test machine; it only guards against something badly wrong.
        assertTrue("one frame took $millis ms", millis < 2_000)
        bitmap.captureRoboImage("src/test/screenshots/$name.png")
    }

    @Test
    fun black() = render("20_wallpaper_black", ThemeMode.BLACK)

    @Test
    fun light() = render("21_wallpaper_light", ThemeMode.LIGHT)

    @Test
    fun systemNight() = render("22_wallpaper_system_night", ThemeMode.SYSTEM, systemDark = true)
}
