package app.memento.wallpaper

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.Typeface
import android.os.Build
import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder
import androidx.core.content.res.ResourcesCompat
import app.memento.R
import app.memento.core.life.LifeCalculator
import app.memento.core.life.LifeState
import app.memento.core.settings.MementoSettings
import app.memento.mementoApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * The weeks grid as a live wallpaper. It never animates and never runs a timer: it draws a
 * single frame when it becomes visible, when the screen size or the settings change, and when
 * the date changes, so it moves on to the next week by itself and otherwise sleeps.
 */
class WeeksWallpaperService : WallpaperService() {

    override fun onCreateEngine(): Engine = WeeksEngine()

    private inner class WeeksEngine : Engine() {
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        private var settings: MementoSettings? = null
        private var visible = false
        private var drawnFor: LocalDate? = null
        private val mono: Typeface? by lazy { runCatching { ResourcesCompat.getFont(this@WeeksWallpaperService, R.font.jetbrains_mono_500) }.getOrNull() }

        private val dateReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                if (visible) drawFrame()
            }
        }

        override fun onCreate(surfaceHolder: SurfaceHolder) {
            super.onCreate(surfaceHolder)
            setTouchEventsEnabled(false)
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_DATE_CHANGED)
                addAction(Intent.ACTION_TIME_CHANGED)
                addAction(Intent.ACTION_TIMEZONE_CHANGED)
            }
            if (Build.VERSION.SDK_INT >= 33) {
                registerReceiver(dateReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                @Suppress("UnspecifiedRegisterReceiverFlag")
                registerReceiver(dateReceiver, filter)
            }
            scope.launch {
                applicationContext.mementoApp.settings.settings.collectLatest {
                    settings = it
                    drawnFor = null
                    if (visible) drawFrame()
                }
            }
        }

        override fun onDestroy() {
            runCatching { unregisterReceiver(dateReceiver) }
            scope.cancel()
            super.onDestroy()
        }

        override fun onVisibilityChanged(visible: Boolean) {
            this.visible = visible
            // Coming back to the home screen only redraws if the day has turned since the last frame.
            if (visible && drawnFor != LocalDate.now()) drawFrame()
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            drawFrame()
        }

        override fun onSurfaceRedrawNeeded(holder: SurfaceHolder) {
            super.onSurfaceRedrawNeeded(holder)
            drawFrame()
        }

        @Synchronized
        private fun drawFrame() {
            val holder = surfaceHolder ?: return
            val frame = holder.surfaceFrame
            if (frame.width() <= 0 || frame.height() <= 0) return
            val today = LocalDate.now()
            val canvas = runCatching { holder.lockHardwareCanvas() }.getOrNull() ?: holder.lockCanvas() ?: return
            try {
                val s = settings
                val life = s?.let { LifeCalculator.state(it.life, today) } as? LifeState.Living
                if (s == null || life == null) {
                    canvas.drawColor(android.graphics.Color.BLACK)
                } else {
                    val night = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
                    WeeksWallpaperArt.draw(canvas, frame.width(), frame.height(), WallpaperFrame.of(s, life.snapshot, night), mono)
                    drawnFor = today
                }
            } finally {
                holder.unlockCanvasAndPost(canvas)
            }
        }
    }
}
