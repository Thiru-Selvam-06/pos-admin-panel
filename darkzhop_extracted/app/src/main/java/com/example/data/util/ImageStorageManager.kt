package com.example.data.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

/**
 * Manages durable local storage of Product and Staff photos inside app-private filesDir (POS-012).
 * - Creates temporary camera capture URIs via FileProvider (${applicationId}.fileprovider).
 * - Corrects EXIF orientation so portrait Camera/Gallery images never render rotated.
 * - Downscales safely to prevent OOM and compresses as JPEG into persistent filesDir storage.
 * - Cleans up replaced/temporary files safely without deleting still-referenced assets.
 */
object ImageStorageManager {

    const val PRODUCT_IMAGES_DIR = "product_images"
    const val STAFF_IMAGES_DIR = "staff_images"
    private const val CAMERA_TEMP_DIR = "camera_temp"
    private const val MAX_DIMENSION_PX = 1024
    private const val JPEG_QUALITY = 85

    /**
     * Creates a temporary file and returns its FileProvider URI for ActivityResultContracts.TakePicture().
     */
    fun createTempCameraCaptureUri(context: Context): Pair<File, Uri> {
        val tempDir = File(context.cacheDir, CAMERA_TEMP_DIR).apply { mkdirs() }
        val tempFile = File(tempDir, "capture_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.jpg")
        val authority = "${context.packageName}.fileprovider"
        val uri = FileProvider.getUriForFile(context, authority, tempFile)
        return tempFile to uri
    }

    /**
     * Imports an image from a content:// or file:// Uri, corrects EXIF rotation, downscales safely,
     * compresses as JPEG into app-private storage, and returns the durable absolute file path.
     */
    suspend fun importAndPersistImage(
        context: Context,
        sourceUri: Uri,
        isStaffPhoto: Boolean = false,
        previousFilePathToCleanup: String? = null
    ): String? = withContext(Dispatchers.IO) {
        try {
            val targetSubDir = if (isStaffPhoto) STAFF_IMAGES_DIR else PRODUCT_IMAGES_DIR
            val destDir = File(context.filesDir, targetSubDir).apply { mkdirs() }

            // 1. Read EXIF orientation safely before decoding
            val rotationDegrees = readExifRotationDegrees(context, sourceUri)

            // 2. Decode bounds first
            val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                BitmapFactory.decodeStream(input, null, boundsOptions)
            }

            if (boundsOptions.outWidth <= 0 || boundsOptions.outHeight <= 0) {
                return@withContext null
            }

            // 3. Calculate sample size to avoid OOM
            var inSampleSize = 1
            val maxSide = maxOf(boundsOptions.outWidth, boundsOptions.outHeight)
            while (maxSide / inSampleSize > MAX_DIMENSION_PX * 1.5) {
                inSampleSize *= 2
            }

            // 4. Decode bitmap with sample size
            val decodeOptions = BitmapFactory.Options().apply { this.inSampleSize = inSampleSize }
            val decodedBitmap = context.contentResolver.openInputStream(sourceUri)?.use { input ->
                BitmapFactory.decodeStream(input, null, decodeOptions)
            } ?: return@withContext null

            // 5. Apply EXIF rotation and downscale if still larger than MAX_DIMENSION_PX
            val orientedBitmap = rotateBitmapIfNeeded(decodedBitmap, rotationDegrees)
            if (orientedBitmap !== decodedBitmap) {
                decodedBitmap.recycle()
            }
            val finalBitmap = scaleBitmapIfNeeded(orientedBitmap, MAX_DIMENSION_PX)

            // 6. Save to persistent file
            val prefix = if (isStaffPhoto) "staff_" else "prod_"
            val destFile = File(destDir, "${prefix}${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}.jpg")
            FileOutputStream(destFile).use { out ->
                finalBitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
                out.flush()
            }

            if (finalBitmap !== orientedBitmap) {
                orientedBitmap.recycle()
            }
            if (!finalBitmap.isRecycled) {
                finalBitmap.recycle()
            }

            // 7. Clean up previous file if replaced
            if (!previousFilePathToCleanup.isNullOrBlank() && previousFilePathToCleanup != destFile.absolutePath) {
                deletePersistedImage(previousFilePathToCleanup)
            }

            destFile.absolutePath
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    /**
     * Deletes a previously persisted local image file if it exists inside app storage.
     */
    fun deletePersistedImage(filePath: String?) {
        if (filePath.isNullOrBlank()) return
        try {
            val file = File(filePath)
            if (file.exists() && file.isFile) {
                file.delete()
            }
        } catch (_: Exception) {
        }
    }

    /**
     * Removes temporary camera capture cache files older than [maxAgeMillis].
     */
    fun cleanupTempCameraFiles(context: Context, maxAgeMillis: Long = 60L * 60L * 1000L) {
        try {
            val tempDir = File(context.cacheDir, CAMERA_TEMP_DIR)
            if (!tempDir.exists() || !tempDir.isDirectory) return
            val cutoff = System.currentTimeMillis() - maxAgeMillis
            tempDir.listFiles()?.forEach { file ->
                if (file.isFile && file.lastModified() < cutoff) {
                    file.delete()
                }
            }
        } catch (_: Exception) {
        }
    }

    /**
     * Checks whether a persisted image path exists and is readable.
     */
    fun isValidLocalImage(filePath: String?): Boolean {
        if (filePath.isNullOrBlank()) return false
        return try {
            val file = File(filePath)
            file.exists() && file.isFile && file.length() > 0L
        } catch (_: Exception) {
            false
        }
    }

    private fun readExifRotationDegrees(context: Context, uri: Uri): Float {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return 0f
        return try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val exif = ExifInterface(stream)
                when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f
        } catch (_: Exception) {
            0f
        }
    }

    private fun rotateBitmapIfNeeded(bitmap: Bitmap, degrees: Float): Bitmap {
        if (degrees == 0f) return bitmap
        val matrix = Matrix().apply { postRotate(degrees) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun scaleBitmapIfNeeded(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= maxDimension && height <= maxDimension) return bitmap

        val ratio = width.toFloat() / height.toFloat()
        val newWidth: Int
        val newHeight: Int
        if (width > height) {
            newWidth = maxDimension
            newHeight = (maxDimension / ratio).toInt().coerceAtLeast(1)
        } else {
            newHeight = maxDimension
            newWidth = (maxDimension * ratio).toInt().coerceAtLeast(1)
        }
        return Bitmap.createScaledBitmap(bitmap, newWidth, newHeight, true)
    }
}
