package com.example.core

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import com.example.data.model.CodeFormat
import com.example.data.model.QrEyeStyle
import com.example.data.model.QrModulePattern
import com.example.data.model.QrStyleConfig
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.google.zxing.qrcode.encoder.Encoder
import java.io.File
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

enum class ReadabilityLevel(val label: String) {
    EXCELLENT("Excellent Scannability"),
    GOOD("Good Scannability"),
    WARNING("Caution: Low Margin"),
    POOR("Hard to Scan")
}

data class ReadabilityAssessment(
    val level: ReadabilityLevel,
    val contrastRatio: Double,
    val message: String,
    val isInverted: Boolean
)

object QrCodeEngine {

    fun assessReadability(style: QrStyleConfig): ReadabilityAssessment {
        val fgLum = relativeLuminance(style.foregroundColorArgb)
        val bgLum = relativeLuminance(style.backgroundColorArgb)
        val lighter = max(fgLum, bgLum)
        val darker = min(fgLum, bgLum)
        val contrast = (lighter + 0.05) / (darker + 0.05)
        val isInverted = fgLum > bgLum
        val logoLarge = style.logoPath != null && style.logoSizeRatio > 0.24f

        return when {
            contrast < 3.0 -> ReadabilityAssessment(
                level = ReadabilityLevel.POOR,
                contrastRatio = contrast,
                message = "Contrast is too low (${String.format("%.1f", contrast)}:1). Choose darker modules on a lighter background.",
                isInverted = isInverted
            )
            isInverted -> ReadabilityAssessment(
                level = ReadabilityLevel.WARNING,
                contrastRatio = contrast,
                message = "Light-on-dark QR codes may fail on older scanners. Use a dark foreground on a light background for best reliability.",
                isInverted = true
            )
            contrast < 4.5 -> ReadabilityAssessment(
                level = ReadabilityLevel.WARNING,
                contrastRatio = contrast,
                message = "Moderate contrast (${String.format("%.1f", contrast)}:1). Increasing contrast will improve low-light scanning.",
                isInverted = false
            )
            logoLarge -> ReadabilityAssessment(
                level = ReadabilityLevel.WARNING,
                contrastRatio = contrast,
                message = "Center logo is large (${(style.logoSizeRatio * 100).toInt()}%). High error correction is active, but keeping it under 24% is safest.",
                isInverted = false
            )
            contrast >= 7.0 -> ReadabilityAssessment(
                level = ReadabilityLevel.EXCELLENT,
                contrastRatio = contrast,
                message = "High contrast (${String.format("%.1f", contrast)}:1). Fast, reliable scanning across all cameras.",
                isInverted = false
            )
            else -> ReadabilityAssessment(
                level = ReadabilityLevel.GOOD,
                contrastRatio = contrast,
                message = "Solid contrast (${String.format("%.1f", contrast)}:1). Ready for everyday scanning.",
                isInverted = false
            )
        }
    }

    fun generateBitmap(
        content: String,
        format: CodeFormat,
        style: QrStyleConfig = QrStyleConfig(),
        sizePx: Int = 900
    ): Result<Bitmap> = runCatching {
        require(content.isNotBlank()) { "Content cannot be empty." }
        if (format == CodeFormat.QR_CODE) {
            generateCustomQrBitmap(content, style, sizePx)
        } else {
            generateBarcodeBitmap(content, format, style, sizePx)
        }
    }

    private fun generateCustomQrBitmap(
        content: String,
        style: QrStyleConfig,
        sizePx: Int
    ): Bitmap {
        val logoBitmap = loadLogoBitmap(style.logoPath)
        val ecLevel = if (logoBitmap != null || style.modulePattern == QrModulePattern.DOTS) {
            ErrorCorrectionLevel.H
        } else {
            ErrorCorrectionLevel.Q
        }
        val hints = mapOf(EncodeHintType.CHARACTER_SET to "UTF-8")
        val qrCode = Encoder.encode(content, ecLevel, hints)
        val matrix = qrCode.matrix
        val matrixSize = matrix.width

        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = style.backgroundColorArgb
            this.style = Paint.Style.FILL
        }
        val fgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = style.foregroundColorArgb
            this.style = Paint.Style.FILL
        }

        val outerRect = RectF(0f, 0f, sizePx.toFloat(), sizePx.toFloat())
        if (style.cornerRounded) {
            val radius = sizePx * 0.06f
            canvas.drawRoundRect(outerRect, radius, radius, bgPaint)
        } else {
            canvas.drawRect(outerRect, bgPaint)
        }

        // Standard 4-module quiet zone for optimal readability
        val quietZoneModules = 3.5f
        val totalModules = matrixSize + quietZoneModules * 2f
        val moduleSize = sizePx / totalModules
        val offset = quietZoneModules * moduleSize

        // Precompute logo safe exclusion zone in module coordinates
        val logoRatio = style.logoSizeRatio.coerceIn(0.12f, 0.26f)
        val logoPixelSize = if (logoBitmap != null) sizePx * logoRatio else 0f
        val logoPadPx = logoPixelSize * 0.14f
        val logoExclusionHalf = (logoPixelSize / 2f) + logoPadPx
        val centerPx = sizePx / 2f

        for (y in 0 until matrixSize) {
            for (x in 0 until matrixSize) {
                if (matrix.get(x, y).toInt() != 1) continue
                if (isInFinderPattern(x, y, matrixSize)) continue

                val left = offset + x * moduleSize
                val top = offset + y * moduleSize
                val cx = left + moduleSize / 2f
                val cy = top + moduleSize / 2f

                // Keep modules cleanly clear of the center logo pad
                if (logoBitmap != null &&
                    kotlin.math.abs(cx - centerPx) < logoExclusionHalf &&
                    kotlin.math.abs(cy - centerPx) < logoExclusionHalf
                ) {
                    continue
                }

                when (style.modulePattern) {
                    QrModulePattern.SQUARE -> {
                        canvas.drawRect(left, top, left + moduleSize + 0.5f, top + moduleSize + 0.5f, fgPaint)
                    }
                    QrModulePattern.ROUNDED -> {
                        val inset = moduleSize * 0.08f
                        val rect = RectF(
                            left + inset,
                            top + inset,
                            left + moduleSize - inset,
                            top + moduleSize - inset
                        )
                        val r = moduleSize * 0.34f
                        canvas.drawRoundRect(rect, r, r, fgPaint)
                    }
                    QrModulePattern.DOTS -> {
                        val radius = moduleSize * 0.43f
                        canvas.drawCircle(cx, cy, radius, fgPaint)
                    }
                    QrModulePattern.DIAMOND -> {
                        val half = moduleSize * 0.48f
                        val path = Path().apply {
                            moveTo(cx, cy - half)
                            lineTo(cx + half, cy)
                            lineTo(cx, cy + half)
                            lineTo(cx - half, cy)
                            close()
                        }
                        canvas.drawPath(path, fgPaint)
                    }
                }
            }
        }

        // Draw the three 7x7 finder eyes with selected eye style
        drawFinderEye(canvas, offset, offset, moduleSize, style.eyeStyle, fgPaint, bgPaint)
        drawFinderEye(
            canvas,
            offset + (matrixSize - 7) * moduleSize,
            offset,
            moduleSize,
            style.eyeStyle,
            fgPaint,
            bgPaint
        )
        drawFinderEye(
            canvas,
            offset,
            offset + (matrixSize - 7) * moduleSize,
            moduleSize,
            style.eyeStyle,
            fgPaint,
            bgPaint
        )

        // Draw optional center logo safely inside rounded pad
        if (logoBitmap != null) {
            val padRect = RectF(
                centerPx - logoExclusionHalf,
                centerPx - logoExclusionHalf,
                centerPx + logoExclusionHalf,
                centerPx + logoExclusionHalf
            )
            val padRadius = if (style.cornerRounded) logoExclusionHalf * 0.32f else logoExclusionHalf * 0.12f
            canvas.drawRoundRect(padRect, padRadius, padRadius, bgPaint)

            val logoRect = RectF(
                centerPx - logoPixelSize / 2f,
                centerPx - logoPixelSize / 2f,
                centerPx + logoPixelSize / 2f,
                centerPx + logoPixelSize / 2f
            )
            val clipPath = Path().apply {
                addRoundRect(logoRect, padRadius * 0.8f, padRadius * 0.8f, Path.Direction.CW)
            }
            canvas.save()
            canvas.clipPath(clipPath)
            canvas.drawBitmap(logoBitmap, null, logoRect, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            canvas.restore()
            logoBitmap.recycle()
        }

        return bitmap
    }

    private fun isInFinderPattern(x: Int, y: Int, size: Int): Boolean {
        val topLeft = x < 7 && y < 7
        val topRight = x >= size - 7 && y < 7
        val bottomLeft = x < 7 && y >= size - 7
        return topLeft || topRight || bottomLeft
    }

    private fun drawFinderEye(
        canvas: Canvas,
        left: Float,
        top: Float,
        moduleSize: Float,
        eyeStyle: QrEyeStyle,
        fgPaint: Paint,
        bgPaint: Paint
    ) {
        val outerSize = 7f * moduleSize
        val outerRect = RectF(left, top, left + outerSize, top + outerSize)
        val innerCutRect = RectF(
            left + moduleSize,
            top + moduleSize,
            left + 6f * moduleSize,
            top + 6f * moduleSize
        )
        val pupilRect = RectF(
            left + 2f * moduleSize,
            top + 2f * moduleSize,
            left + 5f * moduleSize,
            top + 5f * moduleSize
        )

        when (eyeStyle) {
            QrEyeStyle.SQUARE -> {
                canvas.drawRect(outerRect, fgPaint)
                canvas.drawRect(innerCutRect, bgPaint)
                canvas.drawRect(pupilRect, fgPaint)
            }
            QrEyeStyle.ROUNDED -> {
                canvas.drawRoundRect(outerRect, moduleSize * 1.6f, moduleSize * 1.6f, fgPaint)
                canvas.drawRoundRect(innerCutRect, moduleSize * 1.0f, moduleSize * 1.0f, bgPaint)
                canvas.drawRoundRect(pupilRect, moduleSize * 0.8f, moduleSize * 0.8f, fgPaint)
            }
            QrEyeStyle.LEAF -> {
                drawLeafRect(canvas, outerRect, moduleSize * 2.2f, fgPaint)
                drawLeafRect(canvas, innerCutRect, moduleSize * 1.5f, bgPaint)
                drawLeafRect(canvas, pupilRect, moduleSize * 1.1f, fgPaint)
            }
            QrEyeStyle.CIRCLE -> {
                val cx = left + outerSize / 2f
                val cy = top + outerSize / 2f
                canvas.drawCircle(cx, cy, 3.5f * moduleSize, fgPaint)
                canvas.drawCircle(cx, cy, 2.5f * moduleSize, bgPaint)
                canvas.drawCircle(cx, cy, 1.5f * moduleSize, fgPaint)
            }
        }
    }

    private fun drawLeafRect(canvas: Canvas, rect: RectF, radius: Float, paint: Paint) {
        val radii = floatArrayOf(
            radius, radius,   // top-left rounded
            0f, 0f,           // top-right sharp
            radius, radius,   // bottom-right rounded
            0f, 0f            // bottom-left sharp
        )
        val path = Path().apply {
            addRoundRect(rect, radii, Path.Direction.CW)
        }
        canvas.drawPath(path, paint)
    }

    private fun generateBarcodeBitmap(
        content: String,
        format: CodeFormat,
        style: QrStyleConfig,
        sizePx: Int
    ): Bitmap {
        val is1D = !format.isTwoDimensional
        val width = if (is1D) sizePx else sizePx
        val height = if (is1D) (sizePx * 0.56f).toInt() else sizePx
        val quietPadding = (sizePx * 0.08f).toInt()
        val labelSpace = if (is1D) (sizePx * 0.11f).toInt() else 0

        val encodeWidth = width - quietPadding * 2
        val encodeHeight = height - quietPadding * 2 - labelSpace

        val hints = mapOf(
            EncodeHintType.MARGIN to 0,
            EncodeHintType.CHARACTER_SET to "UTF-8"
        )
        val bitMatrix = MultiFormatWriter().encode(
            content,
            format.zxingFormat,
            encodeWidth.coerceAtLeast(120),
            encodeHeight.coerceAtLeast(120),
            hints
        )

        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = style.backgroundColorArgb
            this.style = Paint.Style.FILL
        }
        val outerRect = RectF(0f, 0f, width.toFloat(), height.toFloat())
        if (style.cornerRounded) {
            canvas.drawRoundRect(outerRect, sizePx * 0.04f, sizePx * 0.04f, bgPaint)
        } else {
            canvas.drawRect(outerRect, bgPaint)
        }

        val barBitmap = Bitmap.createBitmap(bitMatrix.width, bitMatrix.height, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(bitMatrix.width * bitMatrix.height)
        for (y in 0 until bitMatrix.height) {
            val rowOffset = y * bitMatrix.width
            for (x in 0 until bitMatrix.width) {
                pixels[rowOffset + x] = if (bitMatrix.get(x, y)) {
                    style.foregroundColorArgb
                } else {
                    style.backgroundColorArgb
                }
            }
        }
        barBitmap.setPixels(pixels, 0, bitMatrix.width, 0, 0, bitMatrix.width, bitMatrix.height)

        val destRect = RectF(
            quietPadding.toFloat(),
            quietPadding.toFloat(),
            (width - quietPadding).toFloat(),
            (height - quietPadding - labelSpace).toFloat()
        )
        canvas.drawBitmap(barBitmap, null, destRect, Paint(Paint.FILTER_BITMAP_FLAG))
        barBitmap.recycle()

        if (is1D) {
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = style.foregroundColorArgb
                textSize = sizePx * 0.052f
                typeface = Typeface.MONOSPACE
                textAlign = Paint.Align.CENTER
                letterSpacing = 0.14f
            }
            val baselineY = height - quietPadding * 0.65f
            canvas.drawText(content, width / 2f, baselineY, textPaint)
        }

        return bitmap
    }

    private fun loadLogoBitmap(path: String?): Bitmap? {
        if (path.isNullOrBlank()) return null
        val file = File(path)
        if (!file.exists()) return null
        return runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
    }

    fun relativeLuminance(argb: Int): Double {
        val r = linearizeChannel(((argb shr 16) and 0xFF) / 255.0)
        val g = linearizeChannel(((argb shr 8) and 0xFF) / 255.0)
        val b = linearizeChannel((argb and 0xFF) / 255.0)
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    private fun linearizeChannel(channel: Double): Double {
        return if (channel <= 0.03928) channel / 12.92 else ((channel + 0.055) / 1.055).pow(2.4)
    }
}
