package de.bordmonitor.app.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.bordmonitor.app.AppContainer
import de.bordmonitor.core.engine.WarmState
import de.bordmonitor.core.engine.WarmUpConfig
import de.bordmonitor.core.engine.WarmUpEvaluator
import de.bordmonitor.core.engine.WarmUpStatus
import de.bordmonitor.core.vehicle.Reading
import de.bordmonitor.core.vehicle.VehicleSnapshot
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn

data class DashboardState(
    val snapshot: VehicleSnapshot,
    val warm: WarmUpStatus,
    val warmOilC: Double,
    val nowMillis: Long,
    val isSimulation: Boolean,
)

class DashboardViewModel(container: AppContainer) : ViewModel() {
    private val link = container.link
    private var previousWarm = WarmState.NO_DATA

    /** Damit veraltete Werte auch ohne neue Daten ausgegraut werden. */
    private val clock = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(1_000)
        }
    }

    val state: StateFlow<DashboardState> =
        combine(link.snapshot, container.settings.warmOilC, clock) { snap, warmOil, _ ->
            val now = System.currentTimeMillis()
            val config = WarmUpConfig(warmOilC = warmOil, coldBelowOilC = minOf(50.0, warmOil - 10))
            val warm = WarmUpEvaluator.evaluate(
                oilC = snap.oilTempC.freshValue(now),
                coolantC = snap.coolantC.freshValue(now),
                rpm = snap.rpm.freshValue(now),
                previous = previousWarm,
                config = config,
            )
            previousWarm = warm.state
            DashboardState(snap, warm, warmOil, now, link.isSimulation)
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            DashboardState(VehicleSnapshot(), WarmUpEvaluator.evaluate(null, null, null, WarmState.NO_DATA), 80.0, 0, true),
        )

    private fun <T> Reading<T>?.freshValue(now: Long): T? = this?.takeIf { it.isFresh(now, FRESH_MS) }?.value

    companion object {
        const val FRESH_MS = 5_000L
    }
}
