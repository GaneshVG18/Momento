package app.memento.notify

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import app.memento.MainActivity
import app.memento.R
import app.memento.core.format.LifeFormat
import app.memento.core.life.LifeCalculator
import app.memento.core.life.LifeState
import app.memento.core.messages.Message
import app.memento.core.messages.MessageLibrary
import app.memento.core.messages.MessagePools
import app.memento.core.messages.MessageRotation
import app.memento.core.messages.Surface
import app.memento.core.schedule.ReminderKind
import app.memento.core.schedule.ReminderPlanner
import app.memento.core.settings.Accent
import app.memento.core.settings.MementoSettings
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * MEMENTO's reminders: one notification channel per kind, one inexact alarm per kind.
 *
 * Alarms use setAndAllowWhileIdle, which needs no exact-alarm permission and lets Android batch
 * the wake-up. A reminder can therefore arrive some minutes after its time; the settings screen
 * says so. After a reboot, a time or time-zone change, an app update or any settings change,
 * every alarm is recomputed from the settings, so nothing is ever scheduled twice.
 */
object Reminders {

    const val ACTION_FIRE = "app.memento.action.REMINDER"
    const val ACTION_LATER = "app.memento.action.REMINDER_LATER"
    const val ACTION_SAVE = "app.memento.action.REMINDER_SAVE"

    const val EXTRA_KIND = "kind"
    const val EXTRA_SCHEDULED_FOR = "scheduled_for"
    const val EXTRA_MESSAGE = "message"
    const val EXTRA_SNOOZED = "snoozed"

    private const val PREFS = "memento_reminders"

    fun channelId(kind: ReminderKind) = when (kind) {
        ReminderKind.MORNING -> "morning"
        ReminderKind.EVENING -> "evening"
        ReminderKind.LATE_NIGHT -> "late_night"
    }

    fun notificationId(kind: ReminderKind) = 2000 + kind.ordinal

    fun createChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channels = ReminderKind.entries.map { kind ->
            val (name, description, importance) = when (kind) {
                ReminderKind.MORNING -> Triple(
                    context.getString(R.string.channel_morning),
                    context.getString(R.string.channel_morning_detail),
                    NotificationManager.IMPORTANCE_DEFAULT,
                )
                ReminderKind.EVENING -> Triple(
                    context.getString(R.string.channel_evening),
                    context.getString(R.string.channel_evening_detail),
                    NotificationManager.IMPORTANCE_DEFAULT,
                )
                // Silent: a sound at 2 am would be the opposite of the point.
                ReminderKind.LATE_NIGHT -> Triple(
                    context.getString(R.string.channel_late_night),
                    context.getString(R.string.channel_late_night_detail),
                    NotificationManager.IMPORTANCE_LOW,
                )
            }
            NotificationChannel(channelId(kind), name, importance).apply {
                this.description = description
                enableVibration(false)
                setShowBadge(false)
            }
        }
        manager.createNotificationChannels(channels)
        PeopleNudges.createChannel(context)
    }

    /** Whether Android will show MEMENTO's notifications at all (permission and app switch). */
    fun canPost(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    /** Cancels every reminder alarm and sets the ones the settings ask for. */
    fun rescheduleAll(
        context: Context,
        settings: MementoSettings,
        now: ZonedDateTime = ZonedDateTime.now(ZoneId.systemDefault()),
    ) {
        for (kind in ReminderKind.entries) schedule(context, settings, kind, now)
        PeopleNudges.schedule(context, settings, now)
    }

    fun schedule(context: Context, settings: MementoSettings, kind: ReminderKind, now: ZonedDateTime) {
        val alarms = context.getSystemService(AlarmManager::class.java) ?: return
        val pending = firePendingIntent(context, kind, at = null, snoozedMessage = null)
        alarms.cancel(pending)
        if (!settings.notificationsEnabled || settings.life == null) return
        val next = ReminderPlanner.nextTrigger(settings.slot(kind), settings.quietHours, now) ?: return
        val millis = next.toInstant().toEpochMilli()
        alarms.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            millis,
            firePendingIntent(context, kind, at = millis, snoozedMessage = null),
        )
    }

    /** Brings the same line back after [ReminderPlanner.snoozeTrigger]; false if it can't. */
    fun snooze(context: Context, settings: MementoSettings, kind: ReminderKind, messageId: String): Boolean {
        val alarms = context.getSystemService(AlarmManager::class.java) ?: return false
        val now = ZonedDateTime.now(ZoneId.systemDefault())
        if (settings.snoozeMinutes <= 0) return false
        val at = ReminderPlanner.snoozeTrigger(now, settings.snoozeMinutes, settings.quietHours) ?: return false
        val millis = at.toInstant().toEpochMilli()
        alarms.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            millis,
            firePendingIntent(context, kind, at = millis, snoozedMessage = messageId),
        )
        return true
    }

    /** Today's line for a kind. Stable for the day, different for each install. */
    fun messageFor(settings: MementoSettings, kind: ReminderKind, date: LocalDate): Message {
        val pool = MessagePools.forCategory(kind.category)
        return MessageRotation.pick(pool, date.toEpochDay(), settings.installSalt + kind.ordinal, Surface.NOTIFICATION)
    }

    fun findMessage(id: String?): Message? = MessageLibrary.all.firstOrNull { it.id == id }

    /** The local date a kind was last shown on, to drop duplicate alarms. */
    fun lastDelivered(context: Context, kind: ReminderKind): LocalDate? =
        prefs(context).getLong(channelId(kind), Long.MIN_VALUE)
            .takeIf { it != Long.MIN_VALUE }
            ?.let(LocalDate::ofEpochDay)

    fun markDelivered(context: Context, kind: ReminderKind, date: LocalDate) {
        prefs(context).edit().putLong(channelId(kind), date.toEpochDay()).apply()
    }

    fun shouldDeliver(context: Context, kind: ReminderKind, scheduledForMillis: Long, now: Instant = Instant.now()): Boolean {
        val scheduled = Instant.ofEpochMilli(scheduledForMillis).atZone(ZoneId.systemDefault())
        return ReminderPlanner.shouldDeliver(scheduled, now, lastDelivered(context, kind))
    }

    /** Shows one reminder. [saved] hides the Save action once the line is a favourite. */
    fun post(context: Context, settings: MementoSettings, kind: ReminderKind, message: Message, silent: Boolean = false) {
        if (!canPost(context)) return
        val today = LocalDate.now()
        val title = when (kind) {
            ReminderKind.MORNING -> context.getString(R.string.reminder_title_morning)
            ReminderKind.EVENING -> context.getString(R.string.reminder_title_evening)
            ReminderKind.LATE_NIGHT -> context.getString(R.string.reminder_title_late_night)
        }
        val dayLine = (LifeCalculator.state(settings.life, today) as? LifeState.Living)?.let {
            context.getString(R.string.reminder_day, LifeFormat.grouped(it.snapshot.elapsedDays + 1))
        }
        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val builder = NotificationCompat.Builder(context, channelId(kind))
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(message.text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message.text))
            .setSubText(dayLine)
            .setContentIntent(open)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setSilent(silent)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setColor(if (settings.accent == Accent.SIGNAL) 0xFFE0301E.toInt() else 0xFF111111.toInt())
        if (message.id !in settings.favourites) {
            builder.addAction(0, context.getString(R.string.reminder_save), actionPendingIntent(context, ACTION_SAVE, kind, message.id))
        }
        if (settings.snoozeMinutes > 0) {
            builder.addAction(0, context.getString(R.string.reminder_later), actionPendingIntent(context, ACTION_LATER, kind, message.id))
        }
        try {
            NotificationManagerCompat.from(context).notify(notificationId(kind), builder.build())
        } catch (_: SecurityException) {
            // Permission was withdrawn between the check and the post. Nothing to show.
        }
    }

    fun cancel(context: Context, kind: ReminderKind) {
        NotificationManagerCompat.from(context).cancel(notificationId(kind))
    }

    private fun firePendingIntent(context: Context, kind: ReminderKind, at: Long?, snoozedMessage: String?): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java)
            .setAction(ACTION_FIRE)
            .putExtra(EXTRA_KIND, kind.name)
        if (at != null) intent.putExtra(EXTRA_SCHEDULED_FOR, at)
        if (snoozedMessage != null) intent.putExtra(EXTRA_SNOOZED, true).putExtra(EXTRA_MESSAGE, snoozedMessage)
        // Regular and snoozed alarms use separate request codes, so a snooze never replaces
        // tomorrow's reminder and vice versa. Extras don't take part in PendingIntent identity.
        val code = (if (snoozedMessage == null) 3000 else 3100) + kind.ordinal
        return PendingIntent.getBroadcast(context, code, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    private fun actionPendingIntent(context: Context, action: String, kind: ReminderKind, messageId: String): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java)
            .setAction(action)
            .putExtra(EXTRA_KIND, kind.name)
            .putExtra(EXTRA_MESSAGE, messageId)
        val code = (if (action == ACTION_SAVE) 3200 else 3300) + kind.ordinal
        return PendingIntent.getBroadcast(context, code, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
