package app.memento.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.glance.appwidget.updateAll
import app.memento.mementoApp
import app.memento.notify.Reminders
import app.memento.core.life.TimeBoundaries
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId

/**
 * Keeping the widget current without waking the phone needlessly.
 *
 * The widget's content only changes at midnight (a new day) and when the part of the day
 * changes (its message). So instead of polling, MEMENTO sets one inexact alarm for the next of
 * those moments, redraws, and sets the next one. Inexact alarms need no special permission and
 * let Android batch the wake-up with others, so the widget may update a few minutes late. That
 * is a deliberate trade for battery; the app never claims minute-exact refresh.
 *
 * The same refresh also runs after a reboot, a time or time-zone change, an app update, and any
 * settings change. The widget's own updatePeriodMillis (3 hours) is a safety net if an alarm is
 * dropped.
 */
object WidgetRefresh {

    const val ACTION_REFRESH = "app.memento.action.REFRESH_WIDGET"

    fun scheduleNext(context: Context, now: Instant = Instant.now(), zone: ZoneId = ZoneId.systemDefault()) {
        val alarms = context.getSystemService(AlarmManager::class.java) ?: return
        val at = TimeBoundaries.nextRefresh(now, zone).toInstant().toEpochMilli()
        // RTC (not RTC_WAKEUP): if the screen is off nobody is looking, and the update runs the
        // next time the phone wakes.
        alarms.set(AlarmManager.RTC, at, pendingIntent(context))
    }

    suspend fun refreshNow(context: Context) {
        MementoWidget().updateAll(context)
        scheduleNext(context)
    }

    private fun pendingIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context,
        REQUEST_CODE,
        Intent(context, WidgetRefreshReceiver::class.java).setAction(ACTION_REFRESH),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private const val REQUEST_CODE = 1001
}

/**
 * Receives the refresh alarm and the system events after which the widget must be redrawn and
 * reminders rescheduled.
 */
class WidgetRefreshReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            WidgetRefresh.ACTION_REFRESH,
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_DATE_CHANGED,
            Intent.ACTION_LOCALE_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            -> Unit
            else -> return
        }
        val pending = goAsync()
        scope.launch {
            try {
                val app = context.applicationContext
                WidgetRefresh.refreshNow(app)
                // After a reboot, clock change or update, reminder alarms are gone or stale.
                if (intent.action != WidgetRefresh.ACTION_REFRESH) {
                    Reminders.rescheduleAll(app, app.mementoApp.settings.current())
                }
            } finally {
                pending.finish()
            }
        }
    }

    private companion object {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    }
}
