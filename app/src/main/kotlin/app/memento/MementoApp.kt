package app.memento

import android.app.Application
import app.memento.data.SettingsRepository
import app.memento.notify.Reminders
import app.memento.widget.WidgetRefresh

/** Holds the app's only long-lived object, the settings store. No other global state. */
class MementoApp : Application() {

    lateinit var settings: SettingsRepository
        private set

    override fun onCreate() {
        super.onCreate()
        settings = SettingsRepository(this)
        WidgetRefresh.scheduleNext(this)
        Reminders.createChannels(this)
    }
}

val android.content.Context.mementoApp: MementoApp get() = applicationContext as MementoApp
