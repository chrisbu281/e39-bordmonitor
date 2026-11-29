package de.bordmonitor.app.ui.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import de.bordmonitor.app.ui.common.FitText
import de.bordmonitor.app.ui.common.Fmt
import de.bordmonitor.app.ui.common.appViewModelFactory
import de.bordmonitor.app.ui.theme.Amber
import de.bordmonitor.app.ui.theme.ColdBlue
import de.bordmonitor.app.ui.theme.Muted
import de.bordmonitor.app.ui.theme.WarmGreen
import de.bordmonitor.app.ui.theme.WarnRed
import de.bordmonitor.core.engine.WarmState
import de.bordmonitor.core.engine.WarmUpStatus
import de.bordmonitor.core.ibus.ObcField
import de.bordmonitor.core.vehicle.Reading

private const val RPM_MAX = 7000
private const val RPM_REDLINE = 6500
private const val OBC_FRESH_MS = 30_000L
private val VALUE_MAX_SP = 72.sp
private val OBC_MAX_SP = 44.sp

@Composable
fun DashboardScreen() {
    val vm: DashboardViewModel = viewModel(factory = appViewModelFactory { DashboardViewModel(it) })
    val s by vm.state.collectAsStateWithLifecycle()
    val snap = s.snapshot
    val now = s.nowMillis

    fun <T> Reading<T>?.fresh(maxAge: Long = DashboardViewModel.FRESH_MS) = this != null && isFresh(now, maxAge)

    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp),
    ) {
        WarmUpBanner(s.warm, snap.oilTempC?.value, s.warmOilC)
        Spacer(Modifier.height(10.dp))
        // Zwei Reihen mit je vier großen Kacheln: auf einen Blick lesbar, auch während der Fahrt.
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val tile = Modifier.weight(1f)
                ValueTile(
                    "Öltemperatur", snap.oilTempC?.value?.let { Fmt.dec(it, 0) }, "°C",
                    snap.oilTempC.fresh(), accent = warmColor(s.warm.state), modifier = tile,
                )
                ValueTile("Öldruck", snap.oilPressureBar?.value?.let { Fmt.dec(it, 1) }, "bar", snap.oilPressureBar.fresh(), modifier = tile)
                RpmTile(snap.rpm?.value, snap.rpm.fresh(), s.warm.rpmLimit, tile)
                ValueTile("Geschwindigkeit", snap.speedKmh?.value?.toString(), "km/h", snap.speedKmh.fresh(), modifier = tile)
            }
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val tile = Modifier.weight(1f)
                ValueTile("Kühlwasser", snap.coolantC?.value?.toString(), "°C", snap.coolantC.fresh(), modifier = tile)
                ValueTile("Außen", snap.outsideC?.value?.toString(), "°C", snap.outsideC.fresh(), modifier = tile)
                ObcTile("Verbrauch", snap.obc[ObcField.CONSUMPTION_1], now, tile)
                ObcTile("Reichweite", snap.obc[ObcField.RANGE], now, tile)
            }
        }
        val status = buildList {
            add(if (s.isSimulation) "Simulierte Daten" else "Live vom Auto")
            snap.ignition?.let { add("Zündung: ${it.value.label}") }
            snap.odometerKm?.let { add(Fmt.km(it.value)) }
            snap.obc[ObcField.AVERAGE_SPEED]?.takeIf { it.isFresh(now, OBC_FRESH_MS) }?.let { add("Ø ${it.value}") }
            add("${Fmt.number(snap.framesReceived.toInt())} Telegramme")
        }
        Text(
            status.joinToString("  ·  "),
            style = MaterialTheme.typography.labelMedium,
            color = Muted,
            modifier = Modifier.padding(vertical = 6.dp),
        )
    }
}

private fun warmColor(state: WarmState): Color = when (state) {
    WarmState.WARM -> WarmGreen
    WarmState.WARMING -> Amber
    WarmState.COLD -> ColdBlue
    WarmState.OIL_UNKNOWN, WarmState.NO_DATA -> Muted
}

@Composable
private fun WarmUpBanner(warm: WarmUpStatus, oilC: Double?, warmOilC: Double) {
    val (color, title, detail) = when {
        warm.overRevWhileCold -> Triple(WarnRed, "Drehzahl zu hoch für kaltes Öl", "Unter ${Fmt.number(warm.rpmLimit ?: 0)} U/min bleiben, bis das Öl warm ist.")
        warm.state == WarmState.WARM -> Triple(WarmGreen, "Betriebswarm", "Öl über ${Fmt.dec(warmOilC, 0)} °C. Volle Leistung frei.")
        warm.state == WarmState.WARMING -> Triple(Amber, "Öl wird warm", "${oilC?.let { Fmt.dec(it, 0) } ?: "–"} °C von ${Fmt.dec(warmOilC, 0)} °C. Noch schonen, max. ${Fmt.number(warm.rpmLimit ?: 0)} U/min.")
        warm.state == WarmState.COLD -> Triple(ColdBlue, "Motor kalt", "Schonend fahren, max. ${Fmt.number(warm.rpmLimit ?: 0)} U/min.")
        warm.state == WarmState.OIL_UNKNOWN -> Triple(Muted, "Öltemperatur fehlt", "Das Kühlwasser wird viel früher warm als das Öl und sagt darüber nichts.")
        else -> Triple(Muted, "Keine Motordaten", "Warte auf Daten vom Dongle.")
    }
    Card(
        // Textfarbe ausdrücklich setzen: Zu einem halbtransparenten Hintergrund findet Material
        // keine passende Inhaltsfarbe und fällt sonst auf Schwarz zurück.
        colors = CardDefaults.cardColors(
            containerColor = color.copy(alpha = 0.18f),
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp)) {
            // Titel einzeilig, Erklärung bricht um: passt auch auf kleine Displays.
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.headlineSmall, color = color, fontWeight = FontWeight.Bold, maxLines = 1)
                Spacer(Modifier.width(12.dp))
                Text(detail, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
            }
            warm.progress?.let { p ->
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { p.toFloat() },
                    color = color,
                    trackColor = color.copy(alpha = 0.2f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                )
            }
        }
    }
}

@Composable
private fun TileCard(modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = modifier.fillMaxHeight(),
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) { content() }
    }
}

@Composable
private fun TileLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/** Wert groß, Einheit klein dahinter, als ein Text, damit beide zusammen skaliert werden. */
private fun valueWithUnit(value: String?, unit: String?): AnnotatedString = buildAnnotatedString {
    append(value ?: "–")
    if (unit != null) {
        withStyle(SpanStyle(fontSize = 0.4.em, color = Muted, fontWeight = FontWeight.Normal)) { append(" $unit") }
    }
}

@Composable
private fun ValueTile(
    label: String,
    value: String?,
    unit: String,
    fresh: Boolean,
    accent: Color? = null,
    modifier: Modifier = Modifier,
) {
    TileCard(modifier) {
        TileLabel(label)
        FitText(
            valueWithUnit(value, unit),
            maxFontSize = VALUE_MAX_SP,
            color = accent ?: MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .alpha(if (fresh) 1f else 0.35f),
        )
    }
}

@Composable
private fun RpmTile(rpm: Int?, fresh: Boolean, coldLimit: Int?, modifier: Modifier) {
    val over = rpm != null && ((coldLimit != null && rpm > coldLimit) || rpm >= RPM_REDLINE)
    TileCard(modifier) {
        TileLabel("Drehzahl · U/min")
        Column(
            Modifier
                .weight(1f)
                .alpha(if (fresh) 1f else 0.35f),
        ) {
            FitText(
                valueWithUnit(rpm?.let(Fmt::number), null),
                maxFontSize = VALUE_MAX_SP,
                color = if (over) WarnRed else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            )
            val fraction = ((rpm ?: 0).toFloat() / RPM_MAX).coerceIn(0f, 1f)
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Muted.copy(alpha = 0.25f)),
            ) {
                if (fraction > 0f) {
                    Spacer(
                        Modifier
                            .fillMaxWidth(fraction)
                            .height(8.dp)
                            .background(if (over) WarnRed else Amber),
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}

@Composable
private fun ObcTile(label: String, reading: Reading<String>?, now: Long, modifier: Modifier) {
    val fresh = reading != null && reading.isFresh(now, OBC_FRESH_MS)
    TileCard(modifier) {
        TileLabel(label)
        FitText(
            valueWithUnit(reading?.value?.ifBlank { null }, null),
            maxFontSize = OBC_MAX_SP,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .alpha(if (fresh) 1f else 0.35f),
        )
    }
}
