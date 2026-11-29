package de.bordmonitor.app

import android.content.Context
import de.bordmonitor.app.data.AppDatabase
import de.bordmonitor.app.data.AppSettings
import de.bordmonitor.app.data.Logbook
import de.bordmonitor.app.live.SimulatedVehicleLink

/** Einfache Abhängigkeitsverwaltung ohne Framework. */
class AppContainer(context: Context) {
    val settings = AppSettings(context)
    val database = AppDatabase.create(context)
    val logbook = Logbook(database, settings)
    val simulatedLink = SimulatedVehicleLink(settings.simulationSpeed)

    /** Später: der USB-Dongle, sobald einer steckt. */
    val link get() = simulatedLink
}
