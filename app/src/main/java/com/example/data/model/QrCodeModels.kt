package com.example.data.model

import com.google.zxing.BarcodeFormat

enum class CodeOrigin {
    SCANNED,
    GENERATED
}

enum class CodeFormat(
    val displayName: String,
    val shortLabel: String,
    val isTwoDimensional: Boolean,
    val zxingFormat: BarcodeFormat,
    val inputHint: String,
    val formatRule: String
) {
    QR_CODE(
        displayName = "QR Code",
        shortLabel = "QR",
        isTwoDimensional = true,
        zxingFormat = BarcodeFormat.QR_CODE,
        inputHint = "Any text, URL, Wi-Fi, vCard...",
        formatRule = "Supports up to ~2,953 bytes"
    ),
    EAN_13(
        displayName = "EAN-13",
        shortLabel = "EAN-13",
        isTwoDimensional = false,
        zxingFormat = BarcodeFormat.EAN_13,
        inputHint = "590123412345 (12 or 13 digits)",
        formatRule = "Enter 12 digits (checksum auto-added) or valid 13 digits"
    ),
    EAN_8(
        displayName = "EAN-8",
        shortLabel = "EAN-8",
        isTwoDimensional = false,
        zxingFormat = BarcodeFormat.EAN_8,
        inputHint = "9638507 (7 or 8 digits)",
        formatRule = "Enter 7 digits (checksum auto-added) or valid 8 digits"
    ),
    UPC_A(
        displayName = "UPC-A",
        shortLabel = "UPC-A",
        isTwoDimensional = false,
        zxingFormat = BarcodeFormat.UPC_A,
        inputHint = "03600029145 (11 or 12 digits)",
        formatRule = "Enter 11 digits (checksum auto-added) or valid 12 digits"
    ),
    UPC_E(
        displayName = "UPC-E",
        shortLabel = "UPC-E",
        isTwoDimensional = false,
        zxingFormat = BarcodeFormat.UPC_E,
        inputHint = "0123456 (7 or 8 digits starting with 0/1)",
        formatRule = "Enter 7 or 8 digits starting with 0 or 1"
    ),
    CODE_128(
        displayName = "Code 128",
        shortLabel = "CODE 128",
        isTwoDimensional = false,
        zxingFormat = BarcodeFormat.CODE_128,
        inputHint = "QRV-2026-00481",
        formatRule = "ASCII characters (letters, digits, symbols)"
    ),
    CODE_39(
        displayName = "Code 39",
        shortLabel = "CODE 39",
        isTwoDimensional = false,
        zxingFormat = BarcodeFormat.CODE_39,
        inputHint = "INV-84920",
        formatRule = "Uppercase A-Z, digits 0-9, and - . $ / + % space"
    ),
    ITF(
        displayName = "ITF (Interleaved 2 of 5)",
        shortLabel = "ITF",
        isTwoDimensional = false,
        zxingFormat = BarcodeFormat.ITF,
        inputHint = "1234567890",
        formatRule = "Even number of numeric digits (minimum 2)"
    ),
    PDF_417(
        displayName = "PDF417",
        shortLabel = "PDF417",
        isTwoDimensional = true,
        zxingFormat = BarcodeFormat.PDF_417,
        inputHint = "Boarding pass, ID, or structured text",
        formatRule = "Stacked 2D barcode for text and numbers"
    ),
    DATA_MATRIX(
        displayName = "Data Matrix",
        shortLabel = "DATA MATRIX",
        isTwoDimensional = true,
        zxingFormat = BarcodeFormat.DATA_MATRIX,
        inputHint = "SN-99284-A1",
        formatRule = "Compact 2D matrix for industrial & logistics labels"
    ),
    AZTEC(
        displayName = "Aztec",
        shortLabel = "AZTEC",
        isTwoDimensional = true,
        zxingFormat = BarcodeFormat.AZTEC,
        inputHint = "TICKET-88412-GATE4",
        formatRule = "High-density 2D transit & ticket code"
    );

    companion object {
        val barcodeOnlyFormats: List<CodeFormat> = entries.filter { it != QR_CODE }

        fun fromNameOrDefault(name: String): CodeFormat =
            entries.firstOrNull { it.name == name } ?: QR_CODE
    }
}

enum class QrContentType(
    val displayName: String,
    val shortName: String
) {
    URL("Website URL", "Website"),
    WIFI("Wi-Fi Network", "Wi-Fi"),
    CONTACT("Contact Card", "Contact"),
    WHATSAPP("WhatsApp Chat", "WhatsApp"),
    EMAIL("Email", "Email"),
    PHONE("Phone Number", "Phone"),
    TEXT("Plain Text", "Text"),
    LOCATION("Location", "Location"),
    SMS("SMS Message", "SMS"),
    CALENDAR("Calendar Event", "Calendar"),
    BARCODE("Barcode", "Barcode");

    companion object {
        val qrGeneratorTypes: List<QrContentType> = listOf(
            URL, WIFI, CONTACT, WHATSAPP, EMAIL, PHONE, TEXT, LOCATION, SMS, CALENDAR
        )

        val homeQuickActions: List<QrContentType> = listOf(
            WIFI, URL, CONTACT, WHATSAPP, EMAIL, PHONE, TEXT, LOCATION
        )

        fun fromNameOrDefault(name: String): QrContentType =
            entries.firstOrNull { it.name == name } ?: TEXT
    }
}

enum class WifiSecurity(val qrToken: String, val label: String) {
    WPA("WPA", "WPA / WPA2 / WPA3"),
    WEP("WEP", "WEP"),
    NOPASS("nopass", "Open (No Password)")
}

enum class QrModulePattern(val label: String) {
    SQUARE("Classic"),
    ROUNDED("Rounded"),
    DOTS("Dots"),
    DIAMOND("Diamond");

    companion object {
        fun fromNameOrDefault(name: String): QrModulePattern =
            entries.firstOrNull { it.name == name } ?: ROUNDED
    }
}

enum class QrEyeStyle(val label: String) {
    SQUARE("Sharp"),
    ROUNDED("Rounded"),
    LEAF("Leaf"),
    CIRCLE("Orb");

    companion object {
        fun fromNameOrDefault(name: String): QrEyeStyle =
            entries.firstOrNull { it.name == name } ?: ROUNDED
    }
}

data class QrStylePreset(
    val name: String,
    val foregroundArgb: Int,
    val backgroundArgb: Int,
    val modulePattern: QrModulePattern,
    val eyeStyle: QrEyeStyle,
    val cornerRounded: Boolean
)

data class QrStyleConfig(
    val foregroundColorArgb: Int = 0xFF0F172A.toInt(),
    val backgroundColorArgb: Int = 0xFFFFFFFF.toInt(),
    val modulePattern: QrModulePattern = QrModulePattern.ROUNDED,
    val eyeStyle: QrEyeStyle = QrEyeStyle.ROUNDED,
    val cornerRounded: Boolean = true,
    val logoSizeRatio: Float = 0.20f,
    val logoPath: String? = null,
    val presetName: String = "Classic Carbon"
) {
    companion object {
        val Presets: List<QrStylePreset> = listOf(
            QrStylePreset(
                name = "Classic Carbon",
                foregroundArgb = 0xFF0F172A.toInt(),
                backgroundArgb = 0xFFFFFFFF.toInt(),
                modulePattern = QrModulePattern.SQUARE,
                eyeStyle = QrEyeStyle.SQUARE,
                cornerRounded = false
            ),
            QrStylePreset(
                name = "Vault Indigo",
                foregroundArgb = 0xFF3730A3.toInt(),
                backgroundArgb = 0xFFFFFFFF.toInt(),
                modulePattern = QrModulePattern.ROUNDED,
                eyeStyle = QrEyeStyle.ROUNDED,
                cornerRounded = true
            ),
            QrStylePreset(
                name = "Electric Violet",
                foregroundArgb = 0xFF5B21B6.toInt(),
                backgroundArgb = 0xFFF8F7FF.toInt(),
                modulePattern = QrModulePattern.DOTS,
                eyeStyle = QrEyeStyle.LEAF,
                cornerRounded = true
            ),
            QrStylePreset(
                name = "Deep Cyan",
                foregroundArgb = 0xFF0E4A5C.toInt(),
                backgroundArgb = 0xFFF0FDFF.toInt(),
                modulePattern = QrModulePattern.ROUNDED,
                eyeStyle = QrEyeStyle.CIRCLE,
                cornerRounded = true
            ),
            QrStylePreset(
                name = "Emerald Vault",
                foregroundArgb = 0xFF065F46.toInt(),
                backgroundArgb = 0xFFECFDF5.toInt(),
                modulePattern = QrModulePattern.DIAMOND,
                eyeStyle = QrEyeStyle.LEAF,
                cornerRounded = true
            ),
            QrStylePreset(
                name = "Midnight Slate",
                foregroundArgb = 0xFF1E1B4B.toInt(),
                backgroundArgb = 0xFFEEF2FF.toInt(),
                modulePattern = QrModulePattern.DOTS,
                eyeStyle = QrEyeStyle.ROUNDED,
                cornerRounded = true
            )
        )

        val ForegroundSwatches: List<Int> = listOf(
            0xFF0F172A.toInt(),
            0xFF000000.toInt(),
            0xFF5146E5.toInt(),
            0xFF3730A3.toInt(),
            0xFF6D28D9.toInt(),
            0xFF0E7490.toInt(),
            0xFF047857.toInt(),
            0xFFBE123C.toInt(),
            0xFFB45309.toInt()
        )

        val BackgroundSwatches: List<Int> = listOf(
            0xFFFFFFFF.toInt(),
            0xFFF8FAFC.toInt(),
            0xFFEEF2FF.toInt(),
            0xFFF5F3FF.toInt(),
            0xFFECFEFF.toInt(),
            0xFFECFDF5.toInt(),
            0xFFFFFBEB.toInt(),
            0xFF0B1020.toInt()
        )
    }
}

enum class ThemePreference(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark");

    companion object {
        fun fromNameOrDefault(name: String): ThemePreference =
            entries.firstOrNull { it.name == name } ?: SYSTEM
    }
}

enum class ExportImageFormat(
    val extension: String,
    val mimeType: String,
    val label: String
) {
    PNG("png", "image/png", "PNG (Lossless)"),
    JPEG("jpg", "image/jpeg", "JPEG (Compact)"),
    WEBP("webp", "image/webp", "WebP (Modern)");

    companion object {
        fun fromNameOrDefault(name: String): ExportImageFormat =
            entries.firstOrNull { it.name == name } ?: PNG
    }
}

data class VaultSettings(
    val themePreference: ThemePreference = ThemePreference.SYSTEM,
    val vibrationEnabled: Boolean = true,
    val scanSoundEnabled: Boolean = true,
    val autoSaveHistory: Boolean = true,
    val defaultExportFormat: ExportImageFormat = ExportImageFormat.PNG
)

data class VaultStats(
    val totalScans: Int = 0,
    val totalGenerated: Int = 0,
    val totalFavorites: Int = 0,
    val totalBarcodes: Int = 0
)

enum class HistoryFilter(val label: String) {
    ALL("All"),
    SCANNED("Scanned"),
    GENERATED("Generated"),
    BARCODES("Barcodes"),
    FAVORITES("Favorites")
}
