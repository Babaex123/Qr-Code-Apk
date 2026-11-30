package com.example.core

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import com.example.data.model.ExportImageFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

object ExportAndShareManager {

    fun copyToClipboard(context: Context, label: String, text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    fun shareText(context: Context, title: String, text: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, "Share via"))
    }

    fun openExternalUri(context: Context, uriString: String): Boolean {
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uriString)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    suspend fun exportBitmapToSafUri(
        context: Context,
        uri: Uri,
        bitmap: Bitmap,
        format: ExportImageFormat
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val stream = context.contentResolver.openOutputStream(uri)
                ?: error("Unable to open destination file for writing.")
            stream.use { out ->
                val compressed = bitmap.compress(toCompressFormat(format), 95, out)
                if (!compressed) error("Failed to encode image in ${format.label} format.")
                out.flush()
            }
        }
    }

    suspend fun shareBitmapImage(
        context: Context,
        bitmap: Bitmap,
        fileBaseName: String,
        format: ExportImageFormat
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.cacheDir, "shared_codes").apply { mkdirs() }
            val safeName = fileBaseName
                .replace(Regex("[^A-Za-z0-9_-]"), "_")
                .take(32)
                .ifBlank { "qrvault_code" }
            val file = File(dir, "${safeName}_${System.currentTimeMillis()}.${format.extension}")
            FileOutputStream(file).use { out ->
                bitmap.compress(toCompressFormat(format), 95, out)
            }
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = format.mimeType
                putExtra(Intent.EXTRA_STREAM, contentUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            withContext(Dispatchers.Main) {
                context.startActivity(Intent.createChooser(shareIntent, "Share QRVault Image"))
            }
        }
    }

    suspend fun copyLogoToInternalStorage(context: Context, sourceUri: Uri): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(sourceUri)?.use {
                    BitmapFactory.decodeStream(it, null, bounds)
                }
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                    error("Selected image could not be decoded.")
                }
                var sample = 1
                while (bounds.outWidth / sample > 512 || bounds.outHeight / sample > 512) {
                    sample *= 2
                }
                val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                val decoded = context.contentResolver.openInputStream(sourceUri)?.use {
                    BitmapFactory.decodeStream(it, null, opts)
                } ?: error("Selected image could not be loaded.")

                val logoDir = File(context.filesDir, "logos").apply { mkdirs() }
                val destFile = File(logoDir, "logo_${System.currentTimeMillis()}.png")
                FileOutputStream(destFile).use { out ->
                    decoded.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                decoded.recycle()
                destFile.absolutePath
            }
        }

    fun calculateCacheSizeBytes(context: Context): Long {
        return folderSizeBytes(context.cacheDir)
    }

    suspend fun clearAppCache(context: Context): Long = withContext(Dispatchers.IO) {
        val freed = calculateCacheSizeBytes(context)
        context.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
        freed
    }

    fun formatBytes(bytes: Long): String {
        return when {
            bytes < 1024L -> "$bytes B"
            bytes < 1024L * 1024L -> String.format("%.1f KB", bytes / 1024.0)
            else -> String.format("%.2f MB", bytes / (1024.0 * 1024.0))
        }
    }

    private fun folderSizeBytes(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    private fun toCompressFormat(format: ExportImageFormat): Bitmap.CompressFormat = when (format) {
        ExportImageFormat.PNG -> Bitmap.CompressFormat.PNG
        ExportImageFormat.JPEG -> Bitmap.CompressFormat.JPEG
        ExportImageFormat.WEBP -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            @Suppress("DEPRECATION")
            Bitmap.CompressFormat.WEBP
        }
    }
}
