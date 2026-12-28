package com.thrux.watchstudio.core.util

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.thrux.watchstudio.core.model.WatchFaceDesign
import java.io.IOException

object GalleryExportUtils {

    const val GOBOULT_FIT_PACKAGE = "com.crrepa.band.boultfit"

    /**
     * Saves a clean 360x360 wallpaper directly into Pictures/ThruxWatchStudio
     * via MediaStore so it appears immediately inside GOBOULT Fit's gallery picker.
     */
    fun saveWallpaperToGallery(
        context: Context,
        design: WatchFaceDesign,
        includeClockOverlays: Boolean = false
    ): Result<Uri> = runCatching {
        val safeName = design.name
            .lowercase()
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .ifBlank { "thrux_wallpaper" }
        val fileName = "${safeName}_${System.currentTimeMillis()}.png"

        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(
                    MediaStore.Images.Media.RELATIVE_PATH,
                    "${Environment.DIRECTORY_PICTURES}/ThruxWatchStudio"
                )
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }

        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: throw IOException("Could not create MediaStore entry for wallpaper.")

        val bitmap = ImageExportUtils.renderToBitmap(
            context = context,
            design = design,
            includeTimeOverlays = includeClockOverlays,
            applyCircularMask = false
        )

        try {
            resolver.openOutputStream(uri)?.use { stream ->
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)) {
                    throw IOException("Failed to compress wallpaper bitmap.")
                }
            } ?: throw IOException("Failed to open gallery output stream.")

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
        } catch (err: Exception) {
            resolver.delete(uri, null, null)
            throw err
        } finally {
            bitmap.recycle()
        }

        uri
    }

    /**
     * Opens the official GOBOULT Fit companion app (com.crrepa.band.boultfit) if installed.
     */
    fun launchGoBoultFit(context: Context): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage(GOBOULT_FIT_PACKAGE)
            ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}
