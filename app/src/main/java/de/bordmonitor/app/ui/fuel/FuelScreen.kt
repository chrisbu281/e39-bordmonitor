package de.bordmonitor.app.ui.fuel

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import de.bordmonitor.app.ui.common.CheckRow
import de.bordmonitor.app.ui.common.ErrorList
import de.bordmonitor.app.ui.common.Fmt
import de.bordmonitor.app.ui.common.FormField
import de.bordmonitor.app.ui.common.appViewModelFactory
import de.bordmonitor.app.ui.theme.Muted
import de.bordmonitor.app.ui.theme.WarnRed
import de.bordmonitor.core.fuel.FuelEntry
import de.bordmonitor.core.fuel.FuelEntryStats
import de.bordmonitor.core.fuel.FuelSummary
import de.bordmonitor.core.fuel.FuelValidationError
import java.time.LocalDate

/** Dialog-Zustand: null = zu, NEW = neue Tankung, sonst die zu bearbeitende. */
private sealed interface FuelDialog {
    data object New : FuelDialog
    data class Edit(val entry: FuelEntry) : FuelDialog
}

@Composable
fun FuelScreen() {
    val vm: FuelViewModel = viewModel(factory = appViewModelFactory { FuelViewModel(it) })
    val state by vm.state.collectAsStateWithLifecycle()
    var dialog by remember { mutableStateOf<FuelDialog?>(null) }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item { SummaryRow(state.summary) }
            if (state.loaded && state.summary.entries.isEmpty()) {
                item {
                    Text(
                        "Noch keine Tankung. Trag beim nächsten Tankstopp Kilometerstand, Liter und Betrag ein. " +
                            "Den Verbrauch kann die App ab der zweiten Volltankung rechnen.",
                        color = Muted,
                        modifier = Modifier.padding(top = 24.dp),
                    )
                }
            }
            items(state.summary.entries, key = { it.entry.id }) { s ->
                FuelRow(s) { dialog = FuelDialog.Edit(s.entry) }
            }
        }
        ExtendedFloatingActionButton(
            onClick = { dialog = FuelDialog.New },
            icon = { Icon(Icons.Filled.Add, contentDescription = null) },
            text = { Text("Tankung eintragen") },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp),
        )
    }

    dialog?.let { d ->
        FuelEntryDialog(
            initial = (d as? FuelDialog.Edit)?.entry,
            suggestedOdometer = state.currentOdometer,
            onSave = vm::save,
            onDelete = { id -> vm.delete(id); dialog = null },
            onDismiss = { dialog = null },
        )
    }
}

@Composable
private fun SummaryRow(summary: FuelSummary) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        StatCard(
            "Ø Verbrauch",
            summary.averageConsumptionLPer100Km?.let { "${Fmt.dec(it, 1)} l/100 km" } ?: "–",
            if (summary.measuredDistanceKm > 0) "über ${Fmt.km(summary.measuredDistanceKm)}" else "ab 2. Volltankung",
            Modifier.weight(1f),
        )
        StatCard(
            "Ø Kosten",
            summary.averageCostPer100KmCents?.let { "${Fmt.euro(it)} /100 km" } ?: "–",
            null,
            Modifier.weight(1f),
        )
        StatCard("Gesamt", Fmt.euro(summary.totalCostCents), "${Fmt.dec(summary.totalLiters, 0)} Liter", Modifier.weight(1f))
    }
}

@Composable
private fun StatCard(label: String, value: String, sub: String?, modifier: Modifier) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant), modifier = modifier) {
        Column(Modifier.padding(12.dp)) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            sub?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Muted) }
        }
    }
}

@Composable
private fun FuelRow(s: FuelEntryStats, onClick: () -> Unit) {
    val e = s.entry
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(Fmt.date(e.date), style = MaterialTheme.typography.titleMedium, modifier = Modifier.width(120.dp))
            Text(Fmt.km(e.odometerKm), modifier = Modifier.width(130.dp))
            Text("${Fmt.dec(e.liters, 2)} l", modifier = Modifier.width(90.dp))
            Text(Fmt.euro(e.totalPriceCents), modifier = Modifier.width(110.dp))
            Text("${Fmt.dec(e.pricePerLiter, 3)} €/l", color = Muted, modifier = Modifier.width(110.dp))
            Spacer(Modifier.weight(1f))
            Text(
                when {
                    !e.fullTank -> "Teilbetankung"
                    s.consumptionLPer100Km != null -> "${Fmt.dec(s.consumptionLPer100Km!!, 1)} l/100 km"
                    else -> "voll"
                },
                fontWeight = if (s.consumptionLPer100Km != null) FontWeight.SemiBold else FontWeight.Normal,
                color = if (s.consumptionLPer100Km != null) MaterialTheme.colorScheme.primary else Muted,
            )
        }
        if (e.note.isNotBlank()) Text(e.note, style = MaterialTheme.typography.bodySmall, color = Muted)
        HorizontalDivider(Modifier.padding(top = 8.dp), color = Muted.copy(alpha = 0.2f))
    }
}

@Composable
private fun FuelEntryDialog(
    initial: FuelEntry?,
    suggestedOdometer: Int?,
    onSave: (FuelEntry) -> List<FuelValidationError>,
    onDelete: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    var date by remember { mutableStateOf(Fmt.date(initial?.date ?: LocalDate.now())) }
    var km by remember { mutableStateOf(initial?.odometerKm?.toString() ?: "") }
    var liters by remember { mutableStateOf(initial?.let { Fmt.dec(it.liters, 2) } ?: "") }
    var price by remember { mutableStateOf(initial?.let { Fmt.centsToInput(it.totalPriceCents) } ?: "") }
    var full by remember { mutableStateOf(initial?.fullTank ?: true) }
    var note by remember { mutableStateOf(initial?.note ?: "") }
    var errors by remember { mutableStateOf<List<String>>(emptyList()) }
    var confirmDelete by remember { mutableStateOf(false) }

    val litersValue = Fmt.parseDecimal(liters)
    val centsValue = Fmt.parseCents(price)
    val perLiter = if (litersValue != null && litersValue > 0 && centsValue != null) centsValue / 100.0 / litersValue else null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Tankung eintragen" else "Tankung bearbeiten") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FormField("Datum", date, { date = it }, KeyboardType.Number, "TT.MM.JJJJ", Modifier.weight(1f))
                    FormField(
                        "Kilometerstand", km, { km = it }, KeyboardType.Number,
                        suggestedOdometer?.let { "zuletzt ${Fmt.number(it)}" }, Modifier.weight(1f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FormField("Liter", liters, { liters = it }, KeyboardType.Decimal, null, Modifier.weight(1f))
                    FormField("Betrag €", price, { price = it }, KeyboardType.Decimal, null, Modifier.weight(1f))
                }
                Text(
                    perLiter?.let { "${Fmt.dec(it, 3)} €/l" } ?: " ",
                    color = Muted,
                    style = MaterialTheme.typography.bodySmall,
                )
                CheckRow("Vollgetankt (bis die Zapfpistole abschaltet)", full) { full = it }
                FormField("Notiz", note, { note = it })
                ErrorList(errors)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val parseErrors = buildList {
                    if (Fmt.parseDate(date) == null) add("Datum bitte als TT.MM.JJJJ eingeben.")
                    if (Fmt.parseInt(km) == null) add("Kilometerstand fehlt.")
                    if (litersValue == null) add("Liter fehlen.")
                    if (centsValue == null) add("Betrag fehlt.")
                }
                if (parseErrors.isNotEmpty()) {
                    errors = parseErrors
                    return@TextButton
                }
                val entry = FuelEntry(
                    id = initial?.id ?: 0, date = Fmt.parseDate(date)!!, odometerKm = Fmt.parseInt(km)!!,
                    liters = litersValue!!, totalPriceCents = centsValue!!, fullTank = full, note = note.trim(),
                )
                val result = onSave(entry)
                if (result.isEmpty()) onDismiss() else errors = result.map { it.message }
            }) { Text("Speichern") }
        },
        dismissButton = {
            Row {
                if (initial != null) {
                    TextButton(onClick = { confirmDelete = true }) { Text("Löschen", color = WarnRed) }
                }
                TextButton(onClick = onDismiss) { Text("Abbrechen") }
            }
        },
    )

    if (confirmDelete && initial != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Tankung löschen?") },
            text = { Text("${Fmt.date(initial.date)}, ${Fmt.km(initial.odometerKm)}, ${Fmt.dec(initial.liters, 2)} l") },
            confirmButton = { TextButton(onClick = { onDelete(initial.id) }) { Text("Löschen", color = WarnRed) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Abbrechen") } },
        )
    }
}
