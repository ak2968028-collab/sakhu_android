package com.sakhuwood.app.model

/** Palla = solid/carved/CNC door shutter. Khidki = window shutter with glass, jali, bars or louvres. */
enum class ShutterKind(val label: String) { PALLA("Palla"), KHIDKI("Khidki") }

enum class ShutterDesign(val kind: ShutterKind, val label: String) {
    PALLA_PLAIN(ShutterKind.PALLA, "Plain"),
    PALLA_2_PANEL(ShutterKind.PALLA, "2 Panel"),
    PALLA_3_PANEL(ShutterKind.PALLA, "3 Panel"),
    PALLA_4_PANEL(ShutterKind.PALLA, "4 Panel"),
    PALLA_6_PANEL(ShutterKind.PALLA, "6 Panel"),
    PALLA_HALF_GLASS(ShutterKind.PALLA, "Half Glass"),
    PALLA_LOUVRE(ShutterKind.PALLA, "Louvre"),
    PALLA_ARCH_PANEL(ShutterKind.PALLA, "Arch Panel"),
    PALLA_CNC_MANDALA(ShutterKind.PALLA, "CNC Mandala"),
    PALLA_CNC_JAALI(ShutterKind.PALLA, "CNC Jaali"),
    PALLA_SLAT_MODERN(ShutterKind.PALLA, "Modern Slat"),
    KHIDKI_GLASS(ShutterKind.KHIDKI, "Glass"),
    KHIDKI_GRID(ShutterKind.KHIDKI, "6-Lite Grid"),
    KHIDKI_JALI(ShutterKind.KHIDKI, "Wire Jali"),
    KHIDKI_BARS(ShutterKind.KHIDKI, "Sariya Bars"),
    KHIDKI_LOUVRE(ShutterKind.KHIDKI, "Louvre"),
    KHIDKI_CASEMENT_MESH(ShutterKind.KHIDKI, "Glass+Mesh"),
    KHIDKI_ARCH_FANLIGHT(ShutterKind.KHIDKI, "Fanlight"),
    KHIDKI_FLUTED_GLASS(ShutterKind.KHIDKI, "Fluted Glass"),
    KHIDKI_GRILL_ORNAMENT(ShutterKind.KHIDKI, "Grill Lattice"),
}

/**
 * The shutter fitted into one opening of a frame. [x], [y] is a point inside that opening in
 * world inches, so the fill stays with its opening when other members are edited.
 */
data class SectionFill(
    val x: Double,
    val y: Double,
    val design: ShutterDesign,
    val leaves: Int = 1,
)
