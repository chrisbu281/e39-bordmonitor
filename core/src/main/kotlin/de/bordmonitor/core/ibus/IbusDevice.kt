package de.bordmonitor.core.ibus

/**
 * Bekannte Teilnehmer am I-/K-Bus.
 *
 * Adressen nach der Community-Dokumentation (wilhelm-docs). Nicht jedes Auto hat jedes Gerät;
 * unbekannte Adressen werden als Hex-Wert angezeigt.
 */
enum class IbusDevice(val address: Int, val shortName: String, val description: String) {
    GM(0x00, "GM", "Grundmodul"),
    SHD(0x08, "SHD", "Schiebedach"),
    CDC(0x18, "CDC", "CD-Wechsler"),
    GT(0x3B, "GT", "Navi-Bildschirm"),
    DIA(0x3F, "DIA", "Diagnose"),
    EWS(0x44, "EWS", "Wegfahrsperre"),
    MFL(0x50, "MFL", "Multifunktionslenkrad"),
    IHKA(0x5B, "IHKA", "Klimaautomatik"),
    PDC(0x60, "PDC", "Park Distance Control"),
    RAD(0x68, "RAD", "Radio"),
    DSP(0x6A, "DSP", "Soundsystem"),
    NAV(0x7F, "NAV", "Navigationsrechner"),
    IKE(0x80, "IKE", "Kombiinstrument"),
    GLO(0xBF, "GLO", "Rundruf"),
    MID(0xC0, "MID", "Multi-Info-Display"),
    TEL(0xC8, "TEL", "Telefon"),
    LCM(0xD0, "LCM", "Lichtmodul"),
    ANZV(0xE7, "ANZV", "Anzeigenverbund"),
    BMBT(0xF0, "BMBT", "Bordmonitor-Bedienteil"),
    LOC(0xFF, "LOC", "Lokaler Rundruf");

    companion object {
        private val byAddress = entries.associateBy { it.address }

        fun of(address: Int): IbusDevice? = byAddress[address]

        fun label(address: Int): String = of(address)?.shortName ?: "0x%02X".format(address)
    }
}
