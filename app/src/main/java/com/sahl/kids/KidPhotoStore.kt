package com.sahl.kids

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.io.FileOutputStream

/**
 * Manages the private read-only photo album stored strictly inside filesDir/kid_photos/.
 * Images are downsampled to max 1600px and EXIF-rotated off the main thread.
 */
object KidPhotoStore {
    const val DIR_NAME = "kid_photos"
    const val MAX_DIMENSION_PX = 1600
    private val SAFE_NAME_REGEX = Regex("^kid_\\d{10,}_\\d{1,4}\\.jpg$")

    fun buildPhotoFilename(timestampMs: Long, sequence: Int): String {
        val safeTs = timestampMs.coerceAtLeast(1_000_000_000L)
        val safeSeq = sequence.coerceIn(0, 9999)
        return "kid_${safeTs}_${safeSeq}.jpg"
    }

    fun isSafePhotoFilename(name: String): Boolean {
        if (name.contains('/') || name.contains('\\') || name.contains("..")) return false
        return SAFE_NAME_REGEX.matches(name)
    }

    fun sortPhotoFilenames(names: Collection<String>): List<String> =
        names.filter { isSafePhotoFilename(it) }.sorted()

    fun photoDir(context: Context): File {
        val dir = File(context.applicationContext.filesDir, DIR_NAME)
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun listPhotos(context: Context): List<File> {
        val dir = photoDir(context)
        val files = dir.listFiles() ?: return emptyList()
        val byName = files.filter { it.isFile && isSafePhotoFilename(it.name) }.associateBy { it.name }
        return sortPhotoFilenames(byName.keys).mapNotNull { byName[it] }
    }

    fun deletePhoto(context: Context, filename: String): Boolean {
        if (!isSafePhotoFilename(filename)) return false
        val target = File(photoDir(context), filename)
        return target.exists() && target.delete()
    }

    fun deleteAll(context: Context) {
        listPhotos(context).forEach { it.delete() }
    }

    /**
     * Imports selected URIs into private storage. Must be called off the main thread.
     * Returns the number of photos successfully imported.
     */
    fun importPhotos(context: Context, uris: List<Uri>): Int {
        val dir = photoDir(context)
        val baseTs = System.currentTimeMillis()
        var imported = 0
        uris.forEachIndexed { index, uri ->
            val bitmap = decodeAndNormalize(context, uri) ?: return@forEachIndexed
            val outFile = File(dir, buildPhotoFilename(baseTs, index))
            val saved = try {
                FileOutputStream(outFile).use { fos ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 88, fos)
                }
            } catch (_: Exception) {
                false
            } finally {
                bitmap.recycle()
            }
            if (saved) imported++ else outFile.delete()
        }
        return imported
    }

    private fun decodeAndNormalize(context: Context, uri: Uri): Bitmap? {
        return try {
            val cr = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            var sampleSize = 1
            while (bounds.outWidth / sampleSize > MAX_DIMENSION_PX * 2 ||
                bounds.outHeight / sampleSize > MAX_DIMENSION_PX * 2
            ) {
                sampleSize *= 2
            }

            val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val raw = cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
                ?: return null

            val orientation = try {
                cr.openInputStream(uri)?.use {
                    ExifInterface(it).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                } ?: ExifInterface.ORIENTATION_NORMAL
            } catch (_: Exception) {
                ExifInterface.ORIENTATION_NORMAL
            }

            val rotated = applyExifOrientation(raw, orientation)
            if (rotated !== raw) raw.recycle()

            val maxSide = maxOf(rotated.width, rotated.height)
            if (maxSide <= MAX_DIMENSION_PX) {
                rotated
            } else {
                val scale = MAX_DIMENSION_PX.toFloat() / maxSide.toFloat()
                val scaled = Bitmap.createScaledBitmap(
                    rotated,
                    (rotated.width * scale).toInt().coerceAtLeast(1),
                    (rotated.height * scale).toInt().coerceAtLeast(1),
                    true
                )
                if (scaled !== rotated) rotated.recycle()
                scaled
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val m = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> m.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> m.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> m.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> m.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> m.preScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                m.postRotate(90f)
                m.preScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                m.postRotate(270f)
                m.preScale(-1f, 1f)
            }
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, m, true)
    }
}
