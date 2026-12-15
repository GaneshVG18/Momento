package app.memento.notify

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import app.memento.MainActivity
import app.memento.R
import app.memento.core.life.LifeCalculator
import app.memento.core.life.LifeState
import app.memento.core.format.LifeFormat
import app.memento.core.settings.Accent
import app.memento.core.settings.MementoSettings
import app.memento.core.story.Frequency
import app.memento.core.story.Story
import app.memento.mementoApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * The weekly nudge to reach out to one person. One inexact alarm on the chosen weekend day,
 * only when reminders are on and someone has the nudge switched on. It names one person a
 * week, taking turns, and says nothing more than a friend would.
 */
object PeopleNudges {

    const val CHANNEL = "people"
    private const val ACTION = "app.memento.action.PEOPLE_NUDGE"
    private const val EXTRA_AT = "at"
    private const val NOTIFICATION_ID = 2100
    private const val REQUEST_CODE = 3400

    fun createChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, context.getString(R.string.channel_people), NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = context.getString(R.string.channel_people_detail)
                enableVibration(false)
                setShowBadge(false)
            },
        )
    }

    fun wanted(settings: MementoSettings): Boolean =
        settings.notificationsEnabled && settings.life != null && settings.people.any { it.nudge }

    fun schedule(context: Context, settings: MementoSettings, now: ZonedDateTime = ZonedDateTime.now(ZoneId.systemDefault())) {
        val alarms = context.getSystemService(AlarmManager::class.java) ?: return
        alarms.cancel(pendingIntent(context, null))
        if (!wanted(settings)) return
        val at = Story.nextNudge(settings.peopleNudgeDay, settings.peopleNudgeTime, now).toInstant().toEpochMilli()
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pendingIntent(context, at))
    }

    /** "Sunday is a good day to call Amma." with the rough count as the second line. */
    fun post(context: Context, settings: MementoSettings, today: LocalDate) {
        if (!Reminders.canPost(context)) return
        val person = Story.nudgeFor(settings.people, today.toEpochDay() / 7) ?: return
        val snapshot = (LifeCalculator.state(settings.life, today) as? LifeState.Living)?.snapshot
        val detail = snapshot?.let {
            val times = Story.timesTogether(it, person)
            val unit = if (person.frequency == Frequency.WEEKLY) "weekends" else "times"
            "Roughly ${LifeFormat.grouped(times)} more $unit together, if you keep it up. An estimate, not a promise."
        }
        val day = today.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.getDefault())
        val text = "$day is a good day to call ${person.name}."
        val open = PendingIntent.getActivity(
            context,
            1,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(text)
            .setContentText(detail)
            .setStyle(NotificationCompat.BigTextStyle().bigText(detail))
            .setContentIntent(open)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setColor(if (settings.accent == Accent.SIGNAL) 0xFFE0301E.toInt() else 0xFF111111.toInt())
            .build()
        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
            // Permission withdrawn between the check and the post.
        }
    }

    private fun pendingIntent(context: Context, at: Long?): PendingIntent {
        val intent = Intent(context, PeopleNudgeReceiver::class.java).setAction(ACTION)
        if (at != null) intent.putExtra(EXTRA_AT, at)
        return PendingIntent.getBroadcast(context, REQUEST_CODE, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    /** True when an alarm is far later than planned (the phone was off), so a stale nudge is skipped. */
    internal fun isStale(scheduledFor: Long, now: Long): Boolean = now - scheduledFor > 6 * 60 * 60 * 1000L
}

/** Fires the weekly nudge and sets the next one. */
class PeopleNudgeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        val pending = goAsync()
        scope.launch {
            try {
                val settings = app.mementoApp.settings.current()
                val at = intent.getLongExtra("at", System.currentTimeMillis())
                if (PeopleNudges.wanted(settings) && !PeopleNudges.isStale(at, System.currentTimeMillis())) {
                    PeopleNudges.post(app, settings, LocalDate.now())
                }
                PeopleNudges.schedule(app, settings)
            } finally {
                pending.finish()
            }
        }
    }

    private companion object {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    }
}
