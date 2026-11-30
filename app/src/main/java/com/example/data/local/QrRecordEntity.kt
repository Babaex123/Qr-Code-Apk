package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.CodeFormat
import com.example.data.model.CodeOrigin
import com.example.data.model.QrContentType
import com.example.data.model.QrEyeStyle
import com.example.data.model.QrModulePattern
import com.example.data.model.QrStyleConfig

@Entity(tableName = "qr_records")
data class QrRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val rawContent: String,
    val displayTitle: String,
    val subtitle: String,
    val origin: String,
    val format: String,
    val contentType: String,
    val isFavorite: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val foregroundColorArgb: Int = 0xFF0F172A.toInt(),
    val backgroundColorArgb: Int = 0xFFFFFFFF.toInt(),
    val modulePattern: String = QrModulePattern.ROUNDED.name,
    val eyeStyle: String = QrEyeStyle.ROUNDED.name,
    val cornerRounded: Boolean = true,
    val logoSizeRatio: Float = 0.20f,
    val logoPath: String? = null
) {
    val codeOrigin: CodeOrigin
        get() = if (origin == CodeOrigin.SCANNED.name) CodeOrigin.SCANNED else CodeOrigin.GENERATED

    val codeFormat: CodeFormat
        get() = CodeFormat.fromNameOrDefault(format)

    val qrContentType: QrContentType
        get() = QrContentType.fromNameOrDefault(contentType)

    fun toStyleConfig(): QrStyleConfig = QrStyleConfig(
        foregroundColorArgb = foregroundColorArgb,
        backgroundColorArgb = backgroundColorArgb,
        modulePattern = QrModulePattern.fromNameOrDefault(modulePattern),
        eyeStyle = QrEyeStyle.fromNameOrDefault(eyeStyle),
        cornerRounded = cornerRounded,
        logoSizeRatio = logoSizeRatio,
        logoPath = logoPath,
        presetName = "Saved Style"
    )
}
