# E39 Bordmonitor

Android-App für ein Android-Radio im BMW E39 (später auch E38): Live-Daten vom I-Bus und von
eigenen Öl-Sensoren, Warmlauf-Anzeige, Tankbuch und Wartungsbuch mit Erinnerungen.

Noch ohne Dongle: Die App läuft mit einer simulierten Fahrt. Die simulierten Bytes gehen durch
denselben I-Bus-Parser wie später die echten Daten.

## Was drin ist

| Bereich | Inhalt |
|---|---|
| Bordmonitor | Öltemperatur, Öldruck, Drehzahl, Geschwindigkeit, Kühlwasser, Außentemperatur, Bordcomputer (Verbrauch, Reichweite, Ø-Tempo), Kilometerstand |
| Warmlauf | „Motor kalt / Öl wird warm / Betriebswarm“ allein nach Öltemperatur, Schwelle einstellbar, Warnung bei hoher Drehzahl mit kaltem Öl |
| Tankbuch | Tankungen mit Liter, Betrag und Kilometerstand; Verbrauch nach Volltank-Methode (Teilbetankungen zählen zur nächsten Volltankung), Kosten pro 100 km |
| Wartungsbuch | Wartungspunkte mit Intervall in Monaten und/oder km (TÜV, Ölwechsel, Bremsflüssigkeit vorbelegt), Verlauf mit Notizen wie Ölsorte, Erinnerung als Benachrichtigung |
| Bus | Rohe Telegramme mit Klartext, Zähler für Prüfsummenfehler. Damit prüfst du später den Dongle. |
| Einstellungen | Mehrere Fahrzeuge, Warmlauf-Schwelle, Zeitraffer der Simulation, CSV-Export |

## Aufbau

```
core/   Reines Kotlin, ohne Android: I-Bus-Parser und -Decoder, Tankbuch- und
        Wartungsberechnung, Warmlauf-Logik, Fahrsimulator. Mit Unit-Tests.
app/    Android-App (Jetpack Compose, Room, WorkManager).
docs/   Hardware: Datenblatt-Notizen (hardware.md), Lochraster-Aufbau mit
        Einkaufsliste und Prüfschritten (dongle-lochraster.md).
```

## Bauen

Voraussetzungen: JDK 17 oder neuer, Android SDK (Plattform 35).

```bash
./gradlew :core:test
```

```bash
./gradlew :app:assembleDebug
```

Die APK liegt dann unter `app/build/outputs/apk/debug/app-debug.apk`.

## Was geprüft ist und was nicht

- **Geprüft:** Parser, Decoder, Tankbuch-, Wartungs- und Warmlauf-Logik per Unit-Tests;
  die Simulation läuft im Test durch die echte Parser-Kette; die APK baut.
- **Nicht am Auto geprüft:** Die Belegung der I-Bus-Telegramme (Zündung 0x11, Kilometerstand 0x17,
  Tempo/Drehzahl 0x18, Temperaturen 0x19, Bordcomputer-Text 0x24) stammt aus der
  Community-Dokumentation (wilhelm-docs). Erst ein Mitschnitt vom eigenen E39 bestätigt sie.
- **Ausgedacht:** Taktung, Verbrauch und Temperaturverläufe der Simulation.
- **Richtwert, nicht vom Hersteller:** 3.500 U/min als Grenze bei kaltem Öl und das
  vorbelegte Ölwechsel-Intervall.

## Nächste Schritte

1. Dongle auf Lochraster aufbauen (`docs/dongle-lochraster.md`), Firmware für den Raspberry Pi Pico.
2. USB-Anbindung in der App (`usb-serial-for-android`) als zweite `VehicleLink`-Implementierung.
3. Mitschnitt einer echten Fahrt, Decoder dagegen prüfen.
4. Genormte OBD-Diagnose über das K+DCAN-Kabel (P-Codes, Ansaugtemperatur, Gemischkorrektur).
