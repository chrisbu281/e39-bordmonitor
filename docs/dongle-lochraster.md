# Dongle, Stufe 1: Aufbau auf Lochraster

Ein Prototyp zum Mithören am I-Bus. Er wird so aufgebaut, dass Senden und Öl-Sensoren später
nur noch dazugelötet werden müssen. Hintergrund zu den Bauteilwerten steht in
[hardware.md](hardware.md). Seitenangaben beziehen sich auf das TH3122-Datenblatt (Rev 004).

| Phase | Was der Dongle kann | Was dafür bestückt wird |
|---|---|---|
| 1 | I-Bus mithören, Daten an die App | Versorgung, Busfilter, TH3122, Empfangsteiler, Pico |
| 2 | Auf dem I-Bus senden (z. B. Bordcomputer-Werte anfragen) | Sendetransistor, Sende-Status |
| 3 | Öl-Temperatur und Öldruck | ADS1115 und Sensor (eigene Anleitung folgt) |

## Einkaufsliste

Phase 1 und 2 zusammen bestellen, das sind nur ein paar Cent mehr.

| Pos. | Bauteil | Wert / Typ | Menge | Phase | Hinweis |
|---|---|---|---|---|---|
| U1 | Bus-Transceiver | **Melexis TH3122.4**, Gehäuse SOIC-16 **breit (300 mil)** | 3 | 1 | Abgekündigt, meist nur über AliExpress. Mehrere kaufen, Fälschungen sind möglich. |
| – | SMD-Adapterplatine | SOIC-16 / SO16W **300 mil** auf DIP, 2,54 mm | 3 | 1 | Muss die **breite** Bauform können (Körper 7,5 mm, S. 12). Viele Adapter haben beide Bauformen. |
| U2 | Mikrocontroller | Raspberry Pi Pico (RP2040), am besten „Pico H“ mit Stiftleisten | 1 | 1 | |
| – | Buchsenleiste | 1×20, 2,54 mm | 2 | 1 | Damit der Pico steckbar bleibt |
| – | Lochrasterplatine | 2,54 mm, ca. 5 × 7 cm | 2 | 1 | Eine als Reserve |
| F1 | Kfz-Flachsicherung mit fliegendem Halter | 1 A | 1 | 1 | Direkt am Abgriff im Auto |
| D1 | Diode (Verpolschutz) | 1N4007 | 1 | 1 | |
| C1 | Elko | 100 µF / 35 V | 1 | 1 | |
| C2 | Keramikkondensator | 47 nF | 1 | 1 | 100 nF geht auch |
| C3 | Keramikkondensator | 82 pF | 1 | 1 | 100 pF geht auch |
| C4 | Kondensator am 5-V-Regler | 10 µF, Keramik (X7R) oder Tantal, ≥ 10 V | 1 | 1 | Datenblatt: mindestens 2 µF, ESR ≤ 5 Ω (S. 6, 8). Keinen billigen Elko nehmen. |
| L1 | Festinduktivität, axial | 33 µH | 1 | 1 | |
| R1 | Widerstand | 10 kΩ | 1 | 1 | |
| R2 | Widerstand | 20 kΩ | 1 | 1 | |
| R3 | Widerstand | 4,7 kΩ | 1 | 2 | |
| R4 | Widerstand | 100 kΩ | 1 | 2 | |
| R5 | Widerstand | 22 kΩ | 1 | 2 | |
| R6 | Widerstand | 47 kΩ | 1 | 2 | |
| R7 | Widerstand (nur Prüfaufbau) | 1 kΩ | 1 | 1 | Für den Test auf dem Tisch |
| Q1 | NPN-Transistor | BC547B (oder BC337) | 1 | 2 | |
| X1 | Schraubklemme | 3-polig, 5,08 mm | 1 | 1 | +12 V, Masse, I-Bus |
| – | Micro-USB-Kabel | Datenkabel, kein reines Ladekabel | 1 | 1 | Pico zum Radio |
| – | Litze, Schrumpfschlauch | | | 1 | |

**Noch nicht bestellen (Phase 3):** ADS1115-Modul, Bosch-Kombisensor für Öldruck und
Öltemperatur, Adapter am Ölfiltergehäuse. Dafür kommt eine eigene Anleitung.

## Schaltung

Alle Massen sind miteinander verbunden: TH3122 Pin 4, 5, 12 und 13, Pico Pin 3 und die
Fahrzeugmasse.

### Versorgung (Phase 1)

Der Dongle hängt an **geschaltetem** Plus (Radio/ACC). Bei abgestelltem Auto ist er stromlos;
ein stromloser TH3122 stört den Bus nicht (S. 6).

```
+12 V geschaltet ──[F1 1 A]──[D1 1N4007 ►|]──┬──────┬──────┬── U1 Pin 1 (VS)
                                             │      │      └── U1 Pin 2 (EN)
                                            C1     C2
                                          100 µF  47 nF
                                             │      │
Masse ───────────────────────────────────────┴──────┴───────── U1 Pin 4, 5, 12, 13
                                                         └──── U1 Pin 7 (SI)
```

Die Kathode von D1 (Ring) zeigt zum TH3122. Beim Elko C1 kommt Minus an Masse.

### Busleitung (Phase 1)

```
I-Bus ──[L1 33 µH]──┬── U1 Pin 6 (BUS)
                    C3
                  82 pF
                    │
                  Masse
```

### 5-V-Regler (Phase 1)

```
U1 Pin 16 (VCC) ──┬── U1 Pin 3 (VTR)
                  C4
                10 µF
                  │
                Masse
```

C4 so nah wie möglich an Pin 16 und Masse. Die 5 V dienen nur dem TH3122 selbst, **nicht** an
den Pico anschließen: Der bekommt seinen Strom über USB vom Radio.

### Empfangen (Phase 1)

RxD liefert 5 V, der Pico verträgt nur 3,3 V. Der Teiler macht aus 5,0 V × 20 / 30 = 3,3 V.

```
U1 Pin 10 (RxD) ──[R1 10 kΩ]──┬── Pico GP1 (Pin 2)
                              R2
                            20 kΩ
                              │
                            Masse
```

### Senden (Phase 2)

Der Pico kann TxD nicht direkt nach High ziehen (braucht 3,75 V, S. 9). Q1 zieht TxD nur nach
Low, High kommt vom internen Pull-up des TH3122. Die Firmware invertiert das Sendesignal.

```
U1 Pin 11 (TxD) ───────────────────── C
                                        Q1 BC547B
Pico GP0 (Pin 1) ──[R3 4,7 kΩ]──┬───── B
                                R4      E
                              100 kΩ    │
                                │       │
                              Masse   Masse
```

**Sicherheit:** Ist der Pico aus oder noch nicht gestartet, hält R4 den Transistor gesperrt.
TxD bleibt High, der Dongle sendet nichts. Hängt TxD doch einmal länger als 3–12 ms auf
Low, schaltet der TH3122 seinen Sender selbst ab (S. 4, 10).

Solange Q1 nicht bestückt ist, kann der Dongle gar nicht senden. Für Phase 1 ist das gewollt.

### Sende-Status (Phase 2)

Zeigt der Firmware, ob der Sender frei ist oder eine Kollision erkannt hat (S. 4).

```
U1 Pin 9 (SEN/STA) ──[R5 22 kΩ]──┬── Pico GP2 (Pin 4)
                                 R6
                               47 kΩ
                                 │
                               Masse
```

### Nicht anschließen

U1 Pin 8 (SO), Pin 14 (RESET) und Pin 15 (SENSE) bleiben frei.

## TH3122-Pinbelegung (S. 11)

| Pin | Name | Verbindung |
|---|---|---|
| 1 | VS | +12 V nach D1 |
| 2 | EN | an VS |
| 3 | VTR | an VCC (Pin 16) |
| 4, 5 | GND | Masse |
| 6 | BUS | über L1 an den I-Bus |
| 7 | SI | Masse |
| 8 | SO | frei |
| 9 | SEN/STA | Phase 2: R5/R6 zu GP2 |
| 10 | RxD | R1/R2 zu GP1 |
| 11 | TxD | Phase 2: Q1 |
| 12, 13 | GND | Masse |
| 14 | RESET | frei |
| 15 | SENSE | frei |
| 16 | VCC | C4, VTR |

## Aufbau und Prüfung

Erst auf dem Tisch prüfen, dann ins Auto.

1. **TH3122 auf den Adapter löten.** Pin 1 ist am Chip mit Punkt oder Kerbe markiert. Danach
   mit Lupe auf Lötbrücken zwischen den Beinchen prüfen.
2. **Phase-1-Teile ohne Pico bestücken.**
3. **Test A, Versorgung:** 12-V-Netzteil oder 9-V-Block an +12 V und Masse.
   - Pin 16 gegen Masse: **4,90–5,10 V** (S. 8).
   - Wird nichts warm.
4. **Test B, Empfang:** R7 (1 kΩ) vom BUS-Anschluss der Klemme nach +12 V. Das simuliert den
   ruhenden Bus.
   - Pin 10 (RxD): etwa 5 V. Am Pico-Anschluss nach dem Teiler: etwa **3,3 V**.
   - R7 stattdessen nach Masse: beide etwa **0 V**.
   - Danach R7 entfernen.
5. **Pico einstecken.** Firmware aufspielen (folgt), App verbinden.
6. **Im Auto die I-Bus-Leitung suchen.** Mit dem Multimeter gegen Masse messen:
   - In Ruhe liegt Bordspannung an (etwa 11–14 V).
   - Bei Busverkehr flackert die Anzeige oder sinkt kurz, z. B. beim Auf- und Zuschließen oder
     bei einer Lenkradtaste.
   - Bei BMW ist die I-Bus-Leitung oft weiß/rot/gelb. Darauf nicht verlassen, sondern messen.
7. **Geschaltetes Plus suchen:** Spannung nur bei Zündschlüssel in Stellung 1 oder 2.
8. **Anschließen:** löten und mit Schrumpfschlauch isolieren, die Sicherung direkt am Abgriff.

## Offen

- Firmware für den Pico (Mithören, Weitergabe an die App über USB).
- USB-Anbindung in der App.
- Phase 3: Öl-Sensoren.
