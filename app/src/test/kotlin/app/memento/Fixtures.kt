package app.memento

import app.memento.core.life.Granularity
import app.memento.core.life.LifeCalculator
import app.memento.core.life.LifeConfig
import app.memento.core.life.LifeGrid
import app.memento.core.messages.MessagePools
import app.memento.core.messages.Surface
import app.memento.core.settings.MementoSettings
import app.memento.core.settings.ThemeMode
import app.memento.ui.home.HomeModel
import java.time.LocalDate
import java.time.LocalDateTime

/** A made-up person for screenshots: born 16 Dec 1996, viewed on 15 Dec 2026, 80-year horizon. */
object Fixtures {
    val today: LocalDate = LocalDate.of(2026, 12, 15)
    val now: LocalDateTime = today.atTime(9, 30)
    val config = LifeConfig(LocalDate.of(1996, 12, 16), 80)

    fun settings(theme: ThemeMode = ThemeMode.LIGHT, life: LifeConfig? = config) =
        MementoSettings(life = life, theme = theme, installSalt = 7L)

    fun home(granularity: Granularity = Granularity.WEEKS, at: LocalDate = today): HomeModel {
        val snapshot = LifeCalculator.snapshot(config, at)
        val message = MessagePools.messageAt(at.atTime(9, 30), 7L, Surface.HOME)
        return HomeModel(
            config = config,
            snapshot = snapshot,
            grid = LifeGrid.of(snapshot, granularity),
            message = message,
            isFavourite = false,
            canPinWidget = true,
        )
    }
}
