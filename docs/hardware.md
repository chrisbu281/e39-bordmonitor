# Dongle-Hardware: Notizen aus dem TH3122-Datenblatt

Stand: Hintergrund zu den Bauteilwerten. Die Schaltung zum Nachbauen steht in
[dongle-lochraster.md](dongle-lochraster.md).
Quelle: Melexis TH3122 Datenblatt Rev 004 (Dec/04), Seitenangaben in Klammern.

## Die zwei Punkte, die den Aufbau bestimmen

### 1. Der Pico kann TxD nicht direkt treiben

- TxD erkennt High erst ab **0,75 × VCC = 3,75 V** (S. 9). Der Pico liefert 3,3 V.
- TxD hat einen internen Pull-up von 250–500 µA nach VCC (S. 9).
- Lösung: TxD nur nach Low ziehen und High dem internen Pull-up überlassen (Open-Drain).
  Als Baustein eignet sich ein Open-Drain-Puffer, z. B. 74LVC1G07. Ein N-MOSFET geht auch,
  dann muss das TX-Signal im Pico invertiert werden.

### 2. Die Ausgänge des TH3122 liefern 5 V

- RxD ist ein 5-V-Push-Pull-Ausgang (S. 11, VOH ≥ VCC − 0,8 V).
- Die GPIOs des RP2040 vertragen keine 5 V. RxD braucht deshalb eine Pegelanpassung, z. B.
  einen 3,3-V-Puffer mit 5-V-tolerantem Eingang (74LVC1G34 oder ähnlich).
- SEN/STA ist bidirektional und hat eigene Pull-up- und Pull-down-Ströme (S. 9). Wie stark
  der Ausgangstreiber ist, sagt das Datenblatt nicht. Ein Spannungsteiler könnte den Pin
  verstellen, deshalb auch hier lieber ein hochohmiger Puffer.

## Was SEN/STA der Firmware sagt

- Low: Sendepfad frei. High: Sendepfad gesperrt (S. 4).
- Gesperrt wird bei einer Kollision: TxD und BUS stimmen innerhalb von 35–70 µs nicht überein
  (Bit-Compare, S. 4 und 10).
- Gesperrt wird auch, wenn TxD länger als 3–12 ms Low hängt (Constant-Low-Abschaltung, S. 4 und 10).
- Wieder frei ist der Pfad, wenn TxD und BUS 0,92–1,8 ms High sind (t_ena, S. 10).

Damit hat die Firmware ein Signal „Bus frei“ und erkennt Kollisionen in Hardware.

## Versorgung

- VS (Bordnetz): 5,25–16 V im Betrieb, Lastabwurf-fest bis 40 V (S. 7).
- Beschaltung laut Applikationsschaltung (S. 6):
  - VS: Verpolschutzdiode, 100 µF und 47 nF.
  - VCC: mindestens 2 µF mit ESR ≤ 5 Ω, in der Applikation 6,8 µF.
  - EN liegt an VS.
- Regler: 5 V ± 2 %, maximal 100 mA (S. 8).
- Verlustleistung: (VS − VCC) × I_VCC + P_BUS, R_thJA ≤ 50 K/W (S. 7). Bei 25 mA für den
  Pico und 14,4 V Bordspannung sind das etwa 0,24 W bzw. etwa 12 K Erwärmung. Das ist unkritisch.
- Ruhestrom: ≤ 100 µA im Betrieb, 35–50 µA im Sleep (S. 8).
- Aufwecken: Jeder Buspuls ab 45 µs schaltet den Regler ein (S. 5).

**Wichtig fürs Parken:** Fehlen VS, VCC oder GND, stört der TH3122 die übrigen Busteilnehmer
nicht (S. 6, „Operating during Disturbances“). Der Dongle kann deshalb an geschaltetem Plus
(Radio/ACC) hängen und zieht bei abgestelltem Auto nichts.

## Busleitung

- LC-Filter am BUS-Pin: 33 µH in Reihe, 82 pF gegen Masse; optional 10 Ω / 100 pF (S. 6).
- Höchstens 9600 Baud bei C_BUS < 25 nF und R_PU > 400 Ω (S. 6). Der I-Bus läuft mit 9600 8E1.
- Polarität ohne Invertierung: TxD Low zieht den Bus Low, RxD folgt dem Bus (S. 3).
  Der UART des Pico passt damit ohne Umkehrung (bis auf die Open-Drain-Frage oben).

## Offen

- Pinbelegung am Radiostecker des E39 (I-Bus, Kl. 30, Kl. R, Masse) am eigenen Auto prüfen.
- Analog-Eingänge für die Öl-Sensoren (ADS1115) mit Schutzbeschaltung.
- Protokoll zwischen Dongle und App (USB-CDC) festlegen.
- TH3122 ist abgekündigt. Wer über AliExpress kauft, sollte mit Fälschungen rechnen und mehrere bestellen.
