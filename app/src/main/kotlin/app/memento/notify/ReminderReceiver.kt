package app.memento.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.memento.core.schedule.ReminderKind
import app.memento.mementoApp
import app.memento.widget.WidgetRefresh
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/** Receives reminder alarms and the Save and Later buttons on a reminder. */
class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val kind = intent.getStringExtra(Reminders.EXTRA_KIND)
            ?.let { name -> ReminderKind.entries.firstOrNull { it.name == name } }
            ?: return
        val app = context.applicationContext
        val pending = goAsync()
        scope.launch {
            try {
                val repo = app.mementoApp.settings
                when (intent.action) {
                    Reminders.ACTION_FIRE -> {
                        val settings = repo.current()
                        val snoozed = intent.getBooleanExtra(Reminders.EXTRA_SNOOZED, false)
                        val scheduledFor = intent.getLongExtra(Reminders.EXTRA_SCHEDULED_FOR, System.currentTimeMillis())
                        val slotOn = settings.notificationsEnabled && settings.slot(kind).enabled && settings.life != null
                        if (snoozed) {
                            val message = Reminders.findMessage(intent.getStringExtra(Reminders.EXTRA_MESSAGE))
                            if (slotOn && message != null) Reminders.post(app, settings, kind, message)
                        } else {
                            if (slotOn && Reminders.shouldDeliver(app, kind, scheduledFor)) {
                                val today = LocalDate.now()
                                Reminders.post(app, settings, kind, Reminders.messageFor(settings, kind, today))
                                Reminders.markDelivered(app, kind, today)
                            }
                            Reminders.schedule(app, settings, kind, ZonedDateTime.now(ZoneId.systemDefault()))
                        }
                    }
                    Reminders.ACTION_LATER -> {
                        Reminders.cancel(app, kind)
                        val id = intent.getStringExtra(Reminders.EXTRA_MESSAGE) ?: return@launch
                        Reminders.snooze(app, repo.current(), kind, id)
                    }
                    Reminders.ACTION_SAVE -> {
                        val id = intent.getStringExtra(Reminders.EXTRA_MESSAGE) ?: return@launch
                        val message = Reminders.findMessage(id) ?: return@launch
                        repo.update { it.copy(favourites = it.favourites + id) }
                        // Show the same reminder again, quietly, without the Save button.
                        Reminders.post(app, repo.current(), kind, message, silent = true)
                        WidgetRefresh.refreshNow(app)
                    }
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
