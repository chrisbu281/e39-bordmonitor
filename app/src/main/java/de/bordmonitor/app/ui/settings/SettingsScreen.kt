package de.bordmonitor.app.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.bordmonitor.app.ui.common.Fmt
import de.bordmonitor.app.ui.common.FormField
import de.bordmonitor.app.ui.common.SectionTitle
import de.bordmonitor.app.ui.theme.Muted
import java.time.LocalDate
import kotlin.math.roundToInt

private val SIM_SPEEDS = listOf(1, 10, 30)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(vm: GarageViewModel) {
    val vehicles by vm.vehicles.collectAsStateWithLifecycle()
    val selectedId by vm.selectedId.collectAsStateWithLifecycle()
    val warmOil by vm.warmOilC.collectAsStateWithLifecycle()
    val simSpeed by vm.simulationSpeed.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val resolver = LocalContext.current.contentResolver

    var newVehicle by remember { mutableStateOf("") }
    var renaming by remember { mutableStateOf<Pair<Long, String>?>(null) }

    val vehicleSlug = vehicles.firstOrNull { it.id == selectedId }?.name
        ?.replace(Regex("[^A-Za-z0-9]+"), "-")?.trim('-').orEmpty().ifEmpty { "fahrzeug" }
    val fuelExport = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        uri?.let { vm.exportFuel(it, resolver) }
    }
    val maintExport = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        uri?.let { vm.exportMaintenance(it, resolver) }
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .widthIn(max = 720.dp),
    ) {
        SectionTitle("Fahrzeuge")
        vehicles.forEach { v ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = v.id == selectedId, onClick = { vm.select(v.id) })
                Text(v.name, modifier = Modifier.weight(1f))
                IconButton(onClick = { renaming = v.id to v.name }) { Icon(Icons.Filled.Edit, contentDescription = "Umbenennen") }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FormField("Neues Fahrzeug, z. B. BMW E38", newVehicle, { newVehicle = it }, KeyboardType.Ascii, null, Modifier.weight(1f))
            FilledTonalButton(onClick = { vm.addVehicle(newVehicle); newVehicle = "" }, enabled = newVehicle.isNotBlank()) {
                Text("Anlegen")
            }
        }

        SectionTitle("Warmlauf")
        Text("Motor gilt als betriebswarm ab ${Fmt.dec(warmOil, 0)} °C Öltemperatur.")
        Slider(
            value = warmOil.toFloat(),
            onValueChange = { vm.setWarmOilC((it / 5).roundToInt() * 5.0) },
            valueRange = 60f..100f,
            steps = 7,
        )

        SectionTitle("Datenquelle")
        Text(
            "Noch ohne Dongle: Die App zeigt eine simulierte Kaltstart-Fahrt. Die Daten laufen durch denselben " +
                "I-Bus-Parser wie später die echten. Simulierte Werte landen nie im Tank- oder Wartungsbuch.",
            color = Muted,
            style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(Modifier.padding(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Zeitraffer")
            SingleChoiceSegmentedButtonRow {
                SIM_SPEEDS.forEachIndexed { i, f ->
                    SegmentedButton(
                        selected = simSpeed == f,
                        onClick = { vm.setSimulationSpeed(f) },
                        shape = SegmentedButtonDefaults.itemShape(i, SIM_SPEEDS.size),
                    ) { Text("$f×") }
                }
            }
            OutlinedButton(onClick = vm::restartSimulation) { Text("Neuer Kaltstart") }
        }

        SectionTitle("Export")
        Text(
            "CSV für Excel oder LibreOffice, für das gewählte Fahrzeug. Das ist deine Sicherung, falls das Radio ausfällt.",
            color = Muted,
            style = MaterialTheme.typography.bodyMedium,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(vertical = 8.dp)) {
            FilledTonalButton(onClick = { fuelExport.launch("tankbuch-$vehicleSlug-${LocalDate.now()}.csv") }) { Text("Tankbuch exportieren") }
            FilledTonalButton(onClick = { maintExport.launch("wartung-$vehicleSlug-${LocalDate.now()}.csv") }) { Text("Wartungsbuch exportieren") }
        }
        Spacer(Modifier.padding(16.dp))
    }

    renaming?.let { (id, current) ->
        var name by remember(id) { mutableStateOf(current) }
        AlertDialog(
            onDismissRequest = { renaming = null },
            title = { Text("Fahrzeug umbenennen") },
            text = { FormField("Name", name, { name = it }, KeyboardType.Ascii) },
            confirmButton = { TextButton(onClick = { vm.renameVehicle(id, name); renaming = null }) { Text("Speichern") } },
            dismissButton = { TextButton(onClick = { renaming = null }) { Text("Abbrechen") } },
        )
    }

    message?.let {
        AlertDialog(
            onDismissRequest = vm::clearMessage,
            text = { Text(it) },
            confirmButton = { TextButton(onClick = vm::clearMessage) { Text("OK") } },
        )
    }
}
