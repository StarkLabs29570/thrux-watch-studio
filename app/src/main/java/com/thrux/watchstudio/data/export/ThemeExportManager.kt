package com.thrux.watchstudio.data.export

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import com.thrux.watchstudio.core.model.WatchFaceDesign
import com.thrux.watchstudio.core.util.ImageExportUtils
import com.thrux.watchstudio.data.repository.WatchFaceRepository
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

enum class ExportFormat(val label: String, val extension: String, val mimeType: String) {
    PNG_WALLPAPER("360×360 PNG Wallpaper (No Clock — GOBOULT Fit)", "png", "image/png"),
    JPEG_WALLPAPER("360×360 JPEG Wallpaper (No Clock — GOBOULT Fit)", "jpg", "image/jpeg"),
    JSON_PROJECT("Theme Project (.json)", "json", "application/json"),
    TWS_BUNDLE("Studio Bundle (.tws zip)", "tws", "application/zip"),
    PNG_FULL("360×360 PNG (Full Static Preview w/ Clock)", "png", "image/png")
}

class ThemeExportManager(
    private val context: Context,
    private val repository: WatchFaceRepository
) {
    fun exportToUri(design: WatchFaceDesign, format: ExportFormat, targetUri: Uri): Result<String> {
        return runCatching {
            val outStream = context.contentResolver.openOutputStream(targetUri)
                ?: error("Unable to open output stream for selected file.")
            outStream.use { stream ->
                when (format) {
                    ExportFormat.PNG_FULL -> {
                        val bmp = ImageExportUtils.renderToBitmap(context, design, includeTimeOverlays = true)
                        bmp.compress(Bitmap.CompressFormat.PNG, 100, stream)
                        bmp.recycle()
                        "Exported full 360×360 PNG preview."
                    }
                    ExportFormat.PNG_WALLPAPER -> {
                        val bmp = ImageExportUtils.renderToBitmap(context, design, includeTimeOverlays = false)
                        bmp.compress(Bitmap.CompressFormat.PNG, 100, stream)
                        bmp.recycle()
                        "Exported 360×360 background PNG ready for GOBOULT Fit gallery import."
                    }
                    ExportFormat.JPEG_WALLPAPER -> {
                        val bmp = ImageExportUtils.renderToBitmap(context, design, includeTimeOverlays = false)
                        bmp.compress(Bitmap.CompressFormat.JPEG, 95, stream)
                        bmp.recycle()
                        "Exported 360×360 background JPEG ready for GOBOULT Fit gallery import."
                    }
                    ExportFormat.JSON_PROJECT -> {
                        val raw = repository.encodePretty(design)
                        stream.write(raw.toByteArray(Charsets.UTF_8))
                        "Exported editable JSON theme project."
                    }
                    ExportFormat.TWS_BUNDLE -> {
                        ZipOutputStream(stream).use { zip ->
                            zip.putNextEntry(ZipEntry("design.json"))
                            zip.write(repository.encodePretty(design).toByteArray(Charsets.UTF_8))
                            zip.closeEntry()

                            val preview = ImageExportUtils.renderToBitmap(context, design, includeTimeOverlays = true)
                            zip.putNextEntry(ZipEntry("preview_360x360.png"))
                            val previewBytes = ByteArrayOutputStream().also {
                                preview.compress(Bitmap.CompressFormat.PNG, 100, it)
                            }.toByteArray()
                            zip.write(previewBytes)
                            zip.closeEntry()
                            preview.recycle()

                            val wall = ImageExportUtils.renderToBitmap(context, design, includeTimeOverlays = false)
                            zip.putNextEntry(ZipEntry("goboult_fit_wallpaper_360x360.png"))
                            val wallBytes = ByteArrayOutputStream().also {
                                wall.compress(Bitmap.CompressFormat.PNG, 100, it)
                            }.toByteArray()
                            zip.write(wallBytes)
                            zip.closeEntry()
                            wall.recycle()
                        }
                        "Exported .tws bundle containing design.json, preview, and GOBOULT Fit wallpaper."
                    }
                }
            }
        }
    }

    fun importDesignFromUri(sourceUri: Uri): Result<WatchFaceDesign> {
        return runCatching {
            val content = context.contentResolver.openInputStream(sourceUri)
                ?.bufferedReader(Charsets.UTF_8)
                ?.use { it.readText() }
                ?: error("Unable to read selected JSON file.")
            repository.decodeFromJson(content)
        }
    }
}
