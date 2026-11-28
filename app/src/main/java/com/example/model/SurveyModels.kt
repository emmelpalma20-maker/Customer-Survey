package com.example.model

enum class Branch(
    val displayName: String,
    val subtitle: String,
    val defaultEndpointUrl: String
) {
    MEDTRUST(
        displayName = "MEDTRUST",
        subtitle = "Medtrust Branch Outlet",
        defaultEndpointUrl = "https://script.google.com/macros/s/AKfycbwra8V6b3G_Ti2n2TALk7UriCrU-VBPwRYuzE-xTpeEYRemSqhVIEGOSpWPwu1eeGWzdQ/exec"
    ),
    DIVERSION(
        displayName = "DIVERSION",
        subtitle = "Diversion Branch Outlet",
        defaultEndpointUrl = "https://script.google.com/macros/s/AKfycbyYCttcV9zi8a5-SSgIOgH-UBLUSU9frnScmlccnGatNAYtJsWYZPkHijcZIYpwlpzA/exec"
    ),
    DOMINO(
        displayName = "DOMINO",
        subtitle = "Domino Branch Outlet",
        defaultEndpointUrl = "https://script.google.com/macros/s/AKfycbxsW05oT4A0NQKfNMMecj9OKoLghIkrYZIb170ljjdt2jgOzTq5Gcaeg1zRs-9IDhCZ/exec"
    ),
    MAIN_BMC(
        displayName = "MAIN BMC",
        subtitle = "Main BMC Branch Outlet",
        defaultEndpointUrl = "https://script.google.com/macros/s/AKfycbxUOQAa1jdbzTTAcVQe5ghe3kD67AQayr2f8WOI7xU7ipqmnXihV9C0xk2i21p_RxNMxg/exec"
    );

    companion object {
        fun fromDisplayName(name: String): Branch =
            entries.firstOrNull { it.displayName.equals(name.trim(), ignoreCase = true) || it.name == name }
                ?: MEDTRUST
    }
}

enum class Shift(
    val label: String,
    val columnRange: String,
    val defaultOpeningTime: String,
    val defaultClosingTime: String
) {
    MORNING("MORNING", "Cols A–D", "07:00 AM", "03:00 PM"),
    MID("MID", "Cols F–I", "11:00 AM", "07:00 PM"),
    NIGHT("NIGHT", "Cols K–N", "03:00 PM", "11:00 PM");

    companion object {
        fun fromLabel(label: String): Shift =
            entries.firstOrNull { it.label.equals(label.trim(), ignoreCase = true) } ?: MORNING
    }
}

enum class ReasonCategory(val label: String, val shortLabel: String) {
    OUT_OF_STOCK("Out Of Stock", "Out of Stock"),
    PRICE_ISSUES("Price Issues", "Price Issues"),
    NO_MONEY("Don't have enough money", "Insufficient Funds"),
    CANVASS("Canvass", "Canvass");

    fun totalCellFor(shift: Shift): String = when (shift) {
        Shift.MORNING -> when (this) {
            OUT_OF_STOCK -> "D12:D15"
            PRICE_ISSUES -> "D17:D20"
            NO_MONEY -> "D22:D25"
            CANVASS -> "D27:D30"
        }
        Shift.MID -> when (this) {
            OUT_OF_STOCK -> "I12:I15"
            PRICE_ISSUES -> "I17:I20"
            NO_MONEY -> "I22:I25"
            CANVASS -> "I27:I30"
        }
        Shift.NIGHT -> when (this) {
            OUT_OF_STOCK -> "N12:N15"
            PRICE_ISSUES -> "N17:N20"
            NO_MONEY -> "N22:N25"
            CANVASS -> "N27:N30"
        }
    }

    fun itemizedRangeFor(shift: Shift): String = when (shift) {
        Shift.MORNING -> when (this) {
            OUT_OF_STOCK -> "A33:A52"
            PRICE_ISSUES -> "B33:B52"
            NO_MONEY -> "C33:C52"
            CANVASS -> "D33:D52"
        }
        Shift.MID -> when (this) {
            OUT_OF_STOCK -> "F33:F52"
            PRICE_ISSUES -> "G33:G52"
            NO_MONEY -> "H33:H52"
            CANVASS -> "I33:I52"
        }
        Shift.NIGHT -> when (this) {
            OUT_OF_STOCK -> "K33:K52"
            PRICE_ISSUES -> "L33:L52"
            NO_MONEY -> "M33:M52"
            CANVASS -> "N33:N52"
        }
    }
}

enum class SyncStatus {
    OFFLINE_SAVED_LOCALLY,
    PENDING_SYNC,
    SYNCING,
    SYNCED,
    ERROR
}
