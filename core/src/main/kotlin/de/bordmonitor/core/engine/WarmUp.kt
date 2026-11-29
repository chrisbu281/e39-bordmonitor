package de.bordmonitor.core.engine

enum class WarmState {
    /** Weder Öl- noch Kühlwassertemperatur bekannt. */
    NO_DATA,

    /** Nur Kühlwasser bekannt. Das Öl braucht deutlich länger, daraus lässt sich nichts ableiten. */
    OIL_UNKNOWN,
    COLD,
    WARMING,
    WARM,
}

data class WarmUpConfig(
    /** Ab dieser Öltemperatur gilt der Motor als betriebswarm. */
    val warmOilC: Double = 80.0,
    /** Darunter gilt er als kalt. */
    val coldBelowOilC: Double = 50.0,
    /** Einmal warm, bleibt er warm, bis das Öl um so viel unter die Schwelle fällt. */
    val hysteresisC: Double = 3.0,
    /** Richtwert, nicht vom Hersteller: Drehzahl, bis zu der bei kaltem Öl gefahren werden sollte. */
    val coldRpmLimit: Int = 3500,
) {
    init {
        require(coldBelowOilC < warmOilC) { "Kalt-Grenze muss unter der Warm-Schwelle liegen" }
        require(hysteresisC >= 0) { "Hysterese darf nicht negativ sein" }
    }
}

data class WarmUpStatus(
    val state: WarmState,
    /** 0.0 bis 1.0, wie weit das Öl von 20 °C bis zur Warm-Schwelle ist. Null ohne Öltemperatur. */
    val progress: Double?,
    /** Empfohlene Höchstdrehzahl, solange nicht warm; sonst null. */
    val rpmLimit: Int?,
    /** True, wenn die aktuelle Drehzahl über der Empfehlung liegt. */
    val overRevWhileCold: Boolean,
)

/**
 * Bewertet, ob der Motor betriebswarm ist. Maßgeblich ist allein die Öltemperatur.
 */
object WarmUpEvaluator {
    private const val PROGRESS_START_C = 20.0

    fun evaluate(
        oilC: Double?,
        coolantC: Int?,
        rpm: Int?,
        previous: WarmState,
        config: WarmUpConfig = WarmUpConfig(),
    ): WarmUpStatus {
        if (oilC == null) {
            val state = if (coolantC == null) WarmState.NO_DATA else WarmState.OIL_UNKNOWN
            return WarmUpStatus(state, progress = null, rpmLimit = null, overRevWhileCold = false)
        }

        val warmThreshold = if (previous == WarmState.WARM) config.warmOilC - config.hysteresisC else config.warmOilC
        val state = when {
            oilC >= warmThreshold -> WarmState.WARM
            oilC < config.coldBelowOilC -> WarmState.COLD
            else -> WarmState.WARMING
        }
        val progress = ((oilC - PROGRESS_START_C) / (config.warmOilC - PROGRESS_START_C)).coerceIn(0.0, 1.0)
        val limit = if (state == WarmState.WARM) null else config.coldRpmLimit
        return WarmUpStatus(
            state = state,
            progress = if (state == WarmState.WARM) 1.0 else progress,
            rpmLimit = limit,
            overRevWhileCold = limit != null && rpm != null && rpm > limit,
        )
    }
}
