package de.bordmonitor.app

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import de.bordmonitor.app.data.FuelEntryEntity
import de.bordmonitor.app.data.ServiceRecordEntity
import de.bordmonitor.app.ui.MainActivity
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

/** Im Test keine WorkManager-Planung. */
class TestApp : BordmonitorApp() {
    override fun scheduleReminders() = Unit
}

/**
 * Startet die echte App in Radio-Auflösung, lässt die Simulation laufen und prüft,
 * dass alle Bildschirme die richtigen, berechneten Werte zeigen.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = TestApp::class, qualifiers = "w1024dp-h600dp-land-mdpi")
class AppSmokeTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val container get() = (compose.activity.application as BordmonitorApp).container

    /** Echte Zeit vergehen lassen; die Simulation läuft auf einem Hintergrund-Thread. */
    private fun waitFor(text: String, substring: Boolean = false, timeoutMs: Long = 15_000) {
        val end = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < end) {
            compose.waitForIdle()
            if (compose.onAllNodesWithText(text, substring = substring).fetchSemanticsNodes().isNotEmpty()) return
            Thread.sleep(100)
        }
        throw AssertionError("Text nicht erschienen: $text")
    }

    @Test
    fun dashboardShowsDecodedLiveData() {
        container.settings.setSimulationSpeed(30)
        waitFor("Simulierte Daten", substring = true)
        waitFor("Zündung: Zündung an", substring = true)
        waitFor("Drehzahl · U/min")
        // Kaltstart: Öl kalt, also Hinweis auf schonendes Fahren.
        waitFor("Motor kalt")
        waitFor("Verbrauch")
        waitFor("Reichweite")
        compose.onNodeWithText("Öltemperatur").assertExists()
    }

    @Test
    fun fuelLogMaintenanceAndBusMonitor() {
        runBlocking {
            container.logbook.ensureSeeded()
            val id = container.settings.selectedVehicleId.value
            val fuel = container.logbook.fuel
            fuel.upsert(FuelEntryEntity(0, id, LocalDate.of(2026, 9, 2).toEpochDay(), 237_210, 61.2, 10_520, true, ""))
            fuel.upsert(FuelEntryEntity(0, id, LocalDate.of(2026, 9, 20).toEpochDay(), 237_780, 64.8, 11_330, true, "viel Autobahn"))
            fuel.upsert(FuelEntryEntity(0, id, LocalDate.of(2026, 10, 9).toEpochDay(), 238_120, 30.0, 5_130, false, ""))
            fuel.upsert(FuelEntryEntity(0, id, LocalDate.of(2026, 10, 30).toEpochDay(), 238_490, 46.3, 7_950, true, ""))

            val m = container.logbook.maintenance
            val oil = m.getItems(id).first { it.name == "Ölwechsel" }
            m.markDone(
                oil.copy(lastDoneEpochDay = LocalDate.of(2026, 3, 8).toEpochDay(), lastDoneKm = 229_100),
                ServiceRecordEntity(0, id, oil.id, LocalDate.of(2026, 3, 8).toEpochDay(), 229_100, "Ölwechsel", "5W-30, 6,5 l", 8_900),
            )
            // Bearbeiten des Wartungspunkts darf die Verknüpfung im Verlauf nicht kappen.
            m.upsertItem(m.getItems(id).first { it.id == oil.id }.copy(notes = "Longlife-Öl"))
            org.junit.Assert.assertEquals(oil.id, m.getRecords(id).single().itemId)
        }

        compose.onNodeWithText("Tankbuch").performClick()
        // (64,8 + 30,0 + 46,3) l auf 1.280 km zwischen erster und letzter Volltankung.
        waitFor("11,0 l/100 km")
        waitFor("über 1.280 km")
        // Letzte Volltankung: Teilbetankung zählt mit, 76,3 l auf 710 km.
        waitFor("10,7 l/100 km")
        waitFor("Teilbetankung")

        compose.onNodeWithText("Wartung").performClick()
        // Ölwechsel bei 229.100 + 10.000 km, Stand laut Tankbuch 238.490: noch 610 km.
        waitFor("noch 610 km", substring = true)
        waitFor("Bald fällig")
        waitFor("5W-30, 6,5 l")

        compose.onNodeWithText("Bus").performClick()
        waitFor("IKE → GLO")
        waitFor("Prüfsummenfehler", substring = true)

        compose.onNodeWithText("Optionen").performClick()
        waitFor("Tankbuch exportieren")
        compose.onAllNodesWithText("BMW E39 530i").fetchSemanticsNodes().isNotEmpty().let { assert(it) }
        compose.onNode(hasText("Neuer Kaltstart")).assertExists()
    }
}
