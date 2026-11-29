package de.bordmonitor.app.ui.bus

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import de.bordmonitor.app.AppContainer
import de.bordmonitor.app.ui.common.Fmt
import de.bordmonitor.app.ui.common.appViewModelFactory
import de.bordmonitor.app.ui.theme.Muted
import de.bordmonitor.core.ibus.IbusDevice
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class BusMonitorViewModel(container: AppContainer) : ViewModel() {
    val log = container.link.busLog
    val stats = container.link.stats
}

/** Rohe Telegramme. Hier sieht man später als Erstes, ob der Dongle sauber mithört. */
@Composable
fun BusMonitorScreen() {
    val vm: BusMonitorViewModel = viewModel(factory = appViewModelFactory { BusMonitorViewModel(it) })
    val log by vm.log.collectAsStateWithLifecycle()
    val stats by vm.stats.collectAsStateWithLifecycle()
    val time = SimpleDateFormat("HH:mm:ss.SSS", Locale.GERMANY)

    Column(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
        Text(
            "Telegramme: ${Fmt.number(stats.framesDecoded.toInt())}   ·   Prüfsummenfehler: ${stats.checksumErrors}" +
                "   ·   verworfene Bytes: ${stats.discardedBytes}",
            style = MaterialTheme.typography.labelLarge,
            color = Muted,
            modifier = Modifier.padding(vertical = 6.dp),
        )
        LazyColumn(
            contentPadding = PaddingValues(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            items(log.asReversed()) { e ->
                Row {
                    Text(time.format(Date(e.atMillis)), fontFamily = FontFamily.Monospace, color = Muted, modifier = Modifier.width(110.dp))
                    Text(
                        "${IbusDevice.label(e.frame.source)} → ${IbusDevice.label(e.frame.destination)}",
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.width(140.dp),
                    )
                    Text(e.description, modifier = Modifier.width(320.dp))
                    Text(e.frame.toHex(), fontFamily = FontFamily.Monospace, color = Muted, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
