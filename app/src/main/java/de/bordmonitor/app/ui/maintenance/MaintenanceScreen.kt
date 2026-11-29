package de.bordmonitor.app.ui.maintenance

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.bordmonitor.app.data.ServiceRecordEntity
import de.bordmonitor.app.ui.common.CheckRow
import de.bordmonitor.app.ui.common.ErrorList
import de.bordmonitor.app.ui.common.Fmt
import de.bordmonitor.app.ui.common.FormField
import de.bordmonitor.app.ui.common.SectionTitle
import de.bordmonitor.app.ui.theme.Amber
import de.bordmonitor.app.ui.theme.Muted
import de.bordmonitor.app.ui.theme.WarmGreen
import de.bordmonitor.app.ui.theme.WarnRed
import de.bordmonitor.core.maintenance.DueInfo
import de.bordmonitor.core.maintenance.DueStatus
import de.bordmonitor.core.maintenance.MaintenanceItem
import java.time.LocalDate
import kotlin.math.abs

private sealed interface MaintDialog {
    data class EditItem(val item: MaintenanceItem?) : MaintDialog
    data class Done(val item: MaintenanceItem) : MaintDialog
    data object FreeRecord : MaintDialog
    data class DeleteRecord(val record: ServiceRecordEntity) : MaintDialog
}

@Composable
fun MaintenanceScreen(vm: MaintenanceViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    var dialog by remember { mutableStateOf<MaintDialog?>(null) }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SectionTitle("Fälligkeiten")
                    Spacer(Modifier.weight(1f))
                    Text(
                        state.currentOdometer?.let { "Stand: ${Fmt.km(it)}" } ?: "Kilometerstand unbekannt",
                        color = Muted,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            items(state.due, key = { it.item.id }) { info ->
                DueCard(
                    info,
                    onDone = { dialog = MaintDialog.Done(info.item) },
                    onEdit = { dialog = MaintDialog.EditItem(info.item) },
                )
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SectionTitle("Verlauf")
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = { dialog = MaintDialog.FreeRecord }) { Text("Sonstige Arbeit eintragen") }
                }
            }
            if (state.loaded && state.records.isEmpty()) {
                item { Text("Noch nichts eingetragen.", color = Muted) }
            }
            items(state.records, key = { "r${it.id}" }) { r ->
                RecordRow(r) { dialog = MaintDialog.DeleteRecord(r) }
            }
        }
        ExtendedFloatingActionButton(
            onClick = { dialog = MaintDialog.EditItem(null) },
            icon = { Icon(Icons.Filled.Add, contentDescription = null) },
            text = { Text("Wartungspunkt") },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp),
        )
    }

    when (val d = dialog) {
        null -> Unit
        is MaintDialog.EditItem -> ItemDialog(
            initial = d.item,
            onSave = { vm.saveItem(it); dialog = null },
            onDelete = { vm.deleteItem(it); dialog = null },
            onDismiss = { dialog = null },
        )
        is MaintDialog.Done -> RecordDialog(
            title = "${d.item.name} erledigt",
            fixedTitle = d.item.name,
            suggestedKm = state.currentOdometer,
            onSave = { _, date, km, notes, cost -> vm.markDone(d.item, date, km, notes, cost); dialog = null },
            onDismiss = { dialog = null },
        )
        MaintDialog.FreeRecord -> RecordDialog(
            title = "Arbeit eintragen",
            fixedTitle = null,
            suggestedKm = state.currentOdometer,
            onSave = { title, date, km, notes, cost -> vm.addRecord(title, date, km, notes, cost); dialog = null },
            onDismiss = { dialog = null },
        )
        is MaintDialog.DeleteRecord -> AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text("Eintrag löschen?") },
            text = {
                Text(
                    "${Fmt.date(d.record.date)}: ${d.record.title}\n\n" +
                        "Der Stand des Wartungspunkts bleibt, wie er ist. Ändere ihn bei Bedarf über „Bearbeiten“.",
                )
            },
            confirmButton = { TextButton(onClick = { vm.deleteRecord(d.record.id); dialog = null }) { Text("Löschen", color = WarnRed) } },
            dismissButton = { TextButton(onClick = { dialog = null }) { Text("Abbrechen") } },
        )
    }
}

private fun statusColor(status: DueStatus): Color = when (status) {
    DueStatus.OVERDUE -> WarnRed
    DueStatus.SOON -> Amber
    DueStatus.OK -> WarmGreen
    DueStatus.UNKNOWN -> Muted
}

private fun statusLabel(status: DueStatus): String = when (status) {
    DueStatus.OVERDUE -> "Überfällig"
    DueStatus.SOON -> "Bald fällig"
    DueStatus.OK -> "In Ordnung"
    DueStatus.UNKNOWN -> "Letzter Termin fehlt"
}

@Composable
private fun DueCard(info: DueInfo, onDone: () -> Unit, onEdit: () -> Unit) {
    val item = info.item
    val color = statusColor(info.status)
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Row(Modifier.height(androidx.compose.foundation.layout.IntrinsicSize.Min)) {
            Box(
                Modifier
                    .width(6.dp)
                    .fillMaxHeight()
                    .background(color),
            )
            Column(
                Modifier
                    .weight(1f)
                    .padding(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(item.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.width(12.dp))
                    Text(statusLabel(info.status), color = color, style = MaterialTheme.typography.labelLarge)
                }
                Text(dueText(info), style = MaterialTheme.typography.bodyLarge)
                Text(intervalText(item), style = MaterialTheme.typography.bodySmall, color = Muted)
                if (item.notes.isNotBlank()) Text(item.notes, style = MaterialTheme.typography.bodySmall, color = Muted)
            }
            Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.Center) {
                FilledTonalButton(onClick = onDone) { Text("Erledigt") }
                TextButton(onClick = onEdit) { Text("Bearbeiten") }
            }
        }
    }
}

private fun dueText(info: DueInfo): String {
    val parts = buildList {
        if (info.dueDate != null && info.daysLeft != null) {
            val d = info.daysLeft!!
            add("${Fmt.date(info.dueDate!!)} (" + if (d >= 0) "in $d Tagen)" else "seit ${abs(d)} Tagen)")
        }
        if (info.dueKm != null) {
            val left = info.kmLeft
            add(
                "bei ${Fmt.km(info.dueKm!!)}" + when {
                    left == null -> " (aktueller Stand unbekannt)"
                    left >= 0 -> " (noch ${Fmt.km(left)})"
                    else -> " (${Fmt.km(-left)} drüber)"
                },
            )
        }
    }
    return if (parts.isEmpty()) "Trag ein, wann es zuletzt gemacht wurde." else "Fällig: " + parts.joinToString(" · ")
}

private fun intervalText(item: MaintenanceItem): String {
    val interval = listOfNotNull(
        item.intervalMonths?.let { "alle $it Monate" },
        item.intervalKm?.let { "alle ${Fmt.km(it)}" },
    ).joinToString(" oder ").ifEmpty { "ohne Intervall" }
    val last = listOfNotNull(item.lastDoneDate?.let(Fmt::date), item.lastDoneKm?.let(Fmt::km)).joinToString(", ")
    return if (last.isEmpty()) interval else "$interval · zuletzt $last"
}

@Composable
private fun RecordRow(r: ServiceRecordEntity, onDelete: () -> Unit) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(Fmt.date(r.date), modifier = Modifier.width(110.dp))
            Text(r.odometerKm?.let(Fmt::km) ?: "", color = Muted, modifier = Modifier.width(120.dp))
            Column(Modifier.weight(1f)) {
                Text(r.title, fontWeight = FontWeight.SemiBold)
                if (r.notes.isNotBlank()) Text(r.notes, style = MaterialTheme.typography.bodySmall, color = Muted)
            }
            r.costCents?.let { Text(Fmt.euro(it), modifier = Modifier.padding(horizontal = 8.dp)) }
            IconButton(onClick = onDelete) { Icon(Icons.Filled.Delete, contentDescription = "Löschen", tint = Muted) }
        }
        HorizontalDivider(color = Muted.copy(alpha = 0.2f))
    }
}

@Composable
private fun ItemDialog(
    initial: MaintenanceItem?,
    onSave: (MaintenanceItem) -> Unit,
    onDelete: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var months by remember { mutableStateOf(initial?.intervalMonths?.toString() ?: "") }
    var km by remember { mutableStateOf(initial?.intervalKm?.toString() ?: "") }
    var lastDate by remember { mutableStateOf(initial?.lastDoneDate?.let(Fmt::date) ?: "") }
    var lastKm by remember { mutableStateOf(initial?.lastDoneKm?.toString() ?: "") }
    var endOfMonth by remember { mutableStateOf(initial?.dueAtEndOfMonth ?: false) }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var errors by remember { mutableStateOf<List<String>>(emptyList()) }
    var confirmDelete by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Neuer Wartungspunkt" else "Wartungspunkt bearbeiten") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FormField("Bezeichnung", name, { name = it }, KeyboardType.Ascii)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FormField("Intervall Monate", months, { months = it }, KeyboardType.Number, null, Modifier.weight(1f))
                    FormField("Intervall km", km, { km = it }, KeyboardType.Number, null, Modifier.weight(1f))
                }
                Text("Was zuerst erreicht ist, zählt. Leer lassen, was nicht gilt.", color = Muted, style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FormField("Zuletzt am", lastDate, { lastDate = it }, KeyboardType.Number, "TT.MM.JJJJ", Modifier.weight(1f))
                    FormField("Zuletzt bei km", lastKm, { lastKm = it }, KeyboardType.Number, null, Modifier.weight(1f))
                }
                CheckRow("Fällig zum Monatsende (wie die TÜV-Plakette)", endOfMonth) { endOfMonth = it }
                FormField("Notizen (z. B. Ölsorte, Menge)", notes, { notes = it })
                ErrorList(errors)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val e = buildList {
                    if (name.isBlank()) add("Bezeichnung fehlt.")
                    if (months.isNotBlank() && (Fmt.parseInt(months) ?: 0) <= 0) add("Monate müssen eine positive Zahl sein.")
                    if (km.isNotBlank() && (Fmt.parseInt(km) ?: 0) <= 0) add("Kilometer-Intervall muss positiv sein.")
                    if (lastDate.isNotBlank() && Fmt.parseDate(lastDate) == null) add("Datum bitte als TT.MM.JJJJ.")
                    if (lastKm.isNotBlank() && Fmt.parseInt(lastKm) == null) add("Kilometerstand ist keine Zahl.")
                }
                if (e.isNotEmpty()) {
                    errors = e
                    return@TextButton
                }
                onSave(
                    MaintenanceItem(
                        id = initial?.id ?: 0,
                        name = name.trim(),
                        intervalMonths = Fmt.parseInt(months),
                        intervalKm = Fmt.parseInt(km),
                        lastDoneDate = Fmt.parseDate(lastDate),
                        lastDoneKm = Fmt.parseInt(lastKm),
                        dueAtEndOfMonth = endOfMonth,
                        notes = notes.trim(),
                    ),
                )
            }) { Text("Speichern") }
        },
        dismissButton = {
            Row {
                if (initial != null) TextButton(onClick = { confirmDelete = true }) { Text("Löschen", color = WarnRed) }
                TextButton(onClick = onDismiss) { Text("Abbrechen") }
            }
        },
    )

    if (confirmDelete && initial != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("„${initial.name}“ löschen?") },
            text = { Text("Einträge im Verlauf bleiben erhalten.") },
            confirmButton = { TextButton(onClick = { onDelete(initial.id) }) { Text("Löschen", color = WarnRed) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Abbrechen") } },
        )
    }
}

@Composable
private fun RecordDialog(
    title: String,
    fixedTitle: String?,
    suggestedKm: Int?,
    onSave: (title: String, date: LocalDate, km: Int?, notes: String, costCents: Long?) -> Unit,
    onDismiss: () -> Unit,
) {
    var what by remember { mutableStateOf(fixedTitle ?: "") }
    var date by remember { mutableStateOf(Fmt.date(LocalDate.now())) }
    var km by remember { mutableStateOf(suggestedKm?.toString() ?: "") }
    var notes by remember { mutableStateOf("") }
    var cost by remember { mutableStateOf("") }
    var errors by remember { mutableStateOf<List<String>>(emptyList()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (fixedTitle == null) FormField("Was wurde gemacht?", what, { what = it }, KeyboardType.Ascii)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FormField("Datum", date, { date = it }, KeyboardType.Number, "TT.MM.JJJJ", Modifier.weight(1f))
                    FormField("Kilometerstand", km, { km = it }, KeyboardType.Number, null, Modifier.weight(1f))
                }
                FormField("Notizen (z. B. Ölsorte, Menge, Filter)", notes, { notes = it })
                FormField("Kosten € (optional)", cost, { cost = it }, KeyboardType.Decimal)
                ErrorList(errors)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val parsedDate = Fmt.parseDate(date)
                val e = buildList {
                    if (what.isBlank()) add("Bitte angeben, was gemacht wurde.")
                    if (parsedDate == null) add("Datum bitte als TT.MM.JJJJ.")
                    if (km.isNotBlank() && Fmt.parseInt(km) == null) add("Kilometerstand ist keine Zahl.")
                    if (cost.isNotBlank() && Fmt.parseCents(cost) == null) add("Kosten sind keine Zahl.")
                }
                if (e.isNotEmpty()) {
                    errors = e
                    return@TextButton
                }
                onSave(what.trim(), parsedDate!!, Fmt.parseInt(km), notes.trim(), Fmt.parseCents(cost))
            }) { Text("Speichern") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Abbrechen") } },
    )
}
