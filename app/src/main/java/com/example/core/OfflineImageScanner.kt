package com.example.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.example.data.model.CodeFormat
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

data class DecodedBarcode(
    val rawValue: String,
    val format: CodeFormat
)

object OfflineImageScanner {

    fun createScannerOptions(): BarcodeScannerOptions {
        return BarcodeScannerOptions.Builder()
            .setBarcodeFormats(
                Barcode.FORMAT_QR_CODE,
                Barcode.FORMAT_EAN_13,
                Barcode.FORMAT_EAN_8,
                Barcode.FORMAT_UPC_A,
                Barcode.FORMAT_UPC_E,
                Barcode.FORMAT_CODE_128,
                Barcode.FORMAT_CODE_39,
                Barcode.FORMAT_ITF,
                Barcode.FORMAT_PDF417,
                Barcode.FORMAT_DATA_MATRIX,
                Barcode.FORMAT_AZTEC
            )
            .build()
    }

    fun mapMlKitFormat(mlKitFormat: Int): CodeFormat? = when (mlKitFormat) {
        Barcode.FORMAT_QR_CODE -> CodeFormat.QR_CODE
        Barcode.FORMAT_EAN_13 -> CodeFormat.EAN_13
        Barcode.FORMAT_EAN_8 -> CodeFormat.EAN_8
        Barcode.FORMAT_UPC_A -> CodeFormat.UPC_A
        Barcode.FORMAT_UPC_E -> CodeFormat.UPC_E
        Barcode.FORMAT_CODE_128 -> CodeFormat.CODE_128
        Barcode.FORMAT_CODE_39 -> CodeFormat.CODE_39
        Barcode.FORMAT_ITF -> CodeFormat.ITF
        Barcode.FORMAT_PDF417 -> CodeFormat.PDF_417
        Barcode.FORMAT_DATA_MATRIX -> CodeFormat.DATA_MATRIX
        Barcode.FORMAT_AZTEC -> CodeFormat.AZTEC
        else -> null
    }

    fun mapZxingFormat(zxingFormat: BarcodeFormat): CodeFormat = when (zxingFormat) {
        BarcodeFormat.QR_CODE -> CodeFormat.QR_CODE
        BarcodeFormat.EAN_13 -> CodeFormat.EAN_13
        BarcodeFormat.EAN_8 -> CodeFormat.EAN_8
        BarcodeFormat.UPC_A -> CodeFormat.UPC_A
        BarcodeFormat.UPC_E -> CodeFormat.UPC_E
        BarcodeFormat.CODE_128 -> CodeFormat.CODE_128
        BarcodeFormat.CODE_39 -> CodeFormat.CODE_39
        BarcodeFormat.ITF -> CodeFormat.ITF
        BarcodeFormat.PDF_417 -> CodeFormat.PDF_417
        BarcodeFormat.DATA_MATRIX -> CodeFormat.DATA_MATRIX
        BarcodeFormat.AZTEC -> CodeFormat.AZTEC
        else -> CodeFormat.QR_CODE
    }

    suspend fun scanFromUri(context: Context, uri: Uri): Result<DecodedBarcode> =
        withContext(Dispatchers.IO) {
            runCatching {
                val bitmap = decodeScaledBitmap(context, uri)
                    ?: error("Could not read the selected image.")
                try {
                    val mlResult = scanBitmapWithMlKit(bitmap)
                    if (mlResult != null) return@runCatching mlResult
                    val zxingResult = scanBitmapWithZxing(bitmap)
                    zxingResult ?: error("No supported QR code or barcode was found in this image.")
                } finally {
                    bitmap.recycle()
                }
            }
        }

    fun scanBitmapWithZxing(bitmap: Bitmap): DecodedBarcode? {
        return runCatching {
            val width = bitmap.width
            val height = bitmap.height
            val pixels = IntArray(width * height)
            bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
            val source = RGBLuminanceSource(width, height, pixels)
            val binaryBitmap = BinaryBitmap(HybridBinarizer(source))
            val reader = MultiFormatReader().apply {
                setHints(
                    mapOf(
                        DecodeHintType.TRY_HARDER to true,
                        DecodeHintType.POSSIBLE_FORMATS to listOf(
                            BarcodeFormat.QR_CODE,
                            BarcodeFormat.EAN_13,
                            BarcodeFormat.EAN_8,
                            BarcodeFormat.UPC_A,
                            BarcodeFormat.UPC_E,
                            BarcodeFormat.CODE_128,
                            BarcodeFormat.CODE_39,
                            BarcodeFormat.ITF,
                            BarcodeFormat.PDF_417,
                            BarcodeFormat.DATA_MATRIX,
                            BarcodeFormat.AZTEC
                        )
                    )
                )
            }
            val result = reader.decode(binaryBitmap)
            DecodedBarcode(
                rawValue = result.text,
                format = mapZxingFormat(result.barcodeFormat)
            )
        }.getOrNull()
    }

    private suspend fun scanBitmapWithMlKit(bitmap: Bitmap): DecodedBarcode? =
        suspendCancellableCoroutine { cont ->
            val scanner = BarcodeScanning.getClient(createScannerOptions())
            val image = InputImage.fromBitmap(bitmap, 0)
            scanner.process(image)
                .addOnSuccessListener { barcodes ->
                    val found = barcodes.firstNotNullOfOrNull { barcode ->
                        val raw = barcode.rawValue?.takeIf { it.isNotBlank() } ?: return@firstNotNullOfOrNull null
                        val format = mapMlKitFormat(barcode.format) ?: return@firstNotNullOfOrNull null
                        DecodedBarcode(rawValue = raw, format = format)
                    }
                    scanner.close()
                    if (cont.isActive) cont.resume(found)
                }
                .addOnFailureListener {
                    scanner.close()
                    if (cont.isActive) cont.resume(null)
                }
        }

    private fun decodeScaledBitmap(context: Context, uri: Uri, maxDim: Int = 1600): Bitmap? {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        }
        val origW = boundsOpts.outWidth
        val origH = boundsOpts.outHeight
        if (origW <= 0 || origH <= 0) return null

        var sampleSize = 1
        while (origW / sampleSize > maxDim || origH / sampleSize > maxDim) {
            sampleSize *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        return context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        }
    }
}
