package de.bordmonitor.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import de.bordmonitor.app.ui.bus.BusMonitorScreen
import de.bordmonitor.app.ui.common.appViewModelFactory
import de.bordmonitor.app.ui.dashboard.DashboardScreen
import de.bordmonitor.app.ui.fuel.FuelScreen
import de.bordmonitor.app.ui.maintenance.MaintenanceScreen
import de.bordmonitor.app.ui.maintenance.MaintenanceViewModel
import de.bordmonitor.app.ui.settings.GarageViewModel
import de.bordmonitor.app.ui.settings.SettingsScreen

enum class Screen(val label: String, val icon: ImageVector) {
    DASHBOARD("Bordmonitor", Icons.Filled.Speed),
    FUEL("Tankbuch", Icons.Filled.LocalGasStation),
    MAINTENANCE("Wartung", Icons.Filled.Build),
    BUS("Bus", Icons.Filled.Memory),
    SETTINGS("Einstellungen", Icons.Filled.Settings),
}

@Composable
fun AppRoot() {
    val garage: GarageViewModel = viewModel(factory = appViewModelFactory { GarageViewModel(it) })
    val maintenance: MaintenanceViewModel = viewModel(factory = appViewModelFactory { MaintenanceViewModel(it) })
    val dueCount by maintenance.dueCount.collectAsStateWithLifecycle()
    var screen by rememberSaveable { mutableStateOf(Screen.DASHBOARD) }

    Row(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding(),
    ) {
        NavigationRail(Modifier.fillMaxHeight()) {
            Spacer(Modifier.padding(top = 8.dp))
            Screen.entries.forEach { s ->
                NavigationRailItem(
                    selected = screen == s,
                    onClick = { screen = s },
                    icon = {
                        if (s == Screen.MAINTENANCE && dueCount > 0) {
                            BadgedBox(badge = { Badge { Text("$dueCount") } }) { Icon(s.icon, contentDescription = s.label) }
                        } else {
                            Icon(s.icon, contentDescription = s.label)
                        }
                    },
                    label = { Text(s.label) },
                )
            }
        }
        Column(Modifier.fillMaxSize()) {
            TopBar(garage)
            Box(Modifier.fillMaxSize()) {
                when (screen) {
                    Screen.DASHBOARD -> DashboardScreen()
                    Screen.FUEL -> FuelScreen()
                    Screen.MAINTENANCE -> MaintenanceScreen(maintenance)
                    Screen.BUS -> BusMonitorScreen()
                    Screen.SETTINGS -> SettingsScreen(garage)
                }
            }
        }
    }
}

@Composable
private fun TopBar(garage: GarageViewModel) {
    val vehicles by garage.vehicles.collectAsStateWithLifecycle()
    val selectedId by garage.selectedId.collectAsStateWithLifecycle()
    val linkLabel by garage.linkLabel.collectAsStateWithLifecycle()
    var open by remember { mutableStateOf(false) }

    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box {
            TextButton(onClick = { open = true }) {
                Text(
                    vehicles.firstOrNull { it.id == selectedId }?.name ?: "Fahrzeug",
                    style = MaterialTheme.typography.titleLarge,
                )
                Icon(Icons.Filled.ArrowDropDown, contentDescription = "Fahrzeug wählen")
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                vehicles.forEach { v ->
                    DropdownMenuItem(text = { Text(v.name) }, onClick = { garage.select(v.id); open = false })
                }
            }
        }
        Spacer(Modifier.weight(1f))
        Text(linkLabel, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(8.dp))
    }
}
