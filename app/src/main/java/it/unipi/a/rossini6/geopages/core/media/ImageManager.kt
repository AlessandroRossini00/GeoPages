package it.unipi.a.rossini6.geopages.core.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
/**
 * Oggetto singleton che gestisce file locali e riproduzione/registrazione dei media creati nell app.
 */
object ImageManager {

    data class LocalImage(
        val uri: Uri,
        val file: File,
    )

    fun createDiaryCoverImage(context: Context): LocalImage {
        val directory = File(context.getExternalFilesDir(null), DIARY_COVERS_DIRECTORY)
        if (!directory.exists()) {
            directory.mkdirs()
        }

        val file = File(directory, "diary_cover_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )

        return LocalImage(uri = uri, file = file)
    }

    fun createPageImage(context: Context): LocalImage {
        val directory = File(context.getExternalFilesDir(null), PAGE_IMAGES_DIRECTORY)
        if (!directory.exists()) {
            directory.mkdirs()
        }

        val file = File(directory, "page_image_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )

        return LocalImage(uri = uri, file = file)
    }

    fun createAvatarImage(context: Context): LocalImage {
        val directory = File(context.getExternalFilesDir(null), AVATARS_DIRECTORY)
        if (!directory.exists()) {
            directory.mkdirs()
        }

        val file = File(directory, "avatar_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )

        return LocalImage(uri = uri, file = file)
    }

    fun localDiaryCoverImage(context: Context, diaryId: String): LocalImage =
        localNamedImage(
            context = context,
            directoryName = DIARY_COVERS_DIRECTORY,
            fileName = "diary_cover_${diaryId.sanitizeFileName()}.jpg",
        )

    fun localPageImage(context: Context, pageId: String): LocalImage =
        localNamedImage(
            context = context,
            directoryName = PAGE_IMAGES_DIRECTORY,
            fileName = "page_image_${pageId.sanitizeFileName()}.jpg",
        )

    fun localAvatarImage(context: Context, userId: String): LocalImage =
        localNamedImage(
            context = context,
            directoryName = AVATARS_DIRECTORY,
            fileName = "avatar_${userId.sanitizeFileName()}.jpg",
        )

    fun copyAvatarImage(context: Context, sourceUri: Uri): LocalImage {
        val avatarImage = createAvatarImage(context)
        context.contentResolver.openInputStream(sourceUri)?.use { input ->
            FileOutputStream(avatarImage.file).use { output ->
                input.copyTo(output)
            }
        } ?: error("Immagine profilo non leggibile.")
        return avatarImage
    }

    fun compressImageFile(
        file: File,
        maxSize: Int = MAX_IMAGE_SIZE_PX,
        quality: Int = JPEG_QUALITY,
    ): Boolean {
        if (!file.exists() || file.length() == 0L) return false

        val options = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        BitmapFactory.decodeFile(file.absolutePath, options)
        if (options.outWidth <= 0 || options.outHeight <= 0) return false

        val sampleSize = calculateInSampleSize(
            width = options.outWidth,
            height = options.outHeight,
            maxSize = maxSize,
        )
        val bitmap = BitmapFactory.Options()
            .apply { inSampleSize = sampleSize }
            .let { decodeOptions ->
                BitmapFactory.decodeFile(file.absolutePath, decodeOptions)
            } ?: return false

        val resizedBitmap = bitmap.scaleToMaxSize(maxSize)
        val rotatedBitmap = resizedBitmap.rotateToFileOrientation(file)
        val compressedFile = File(file.parentFile, "${file.nameWithoutExtension}_compressed.jpg")

        FileOutputStream(compressedFile).use { output ->
            rotatedBitmap.compress(Bitmap.CompressFormat.JPEG, quality.coerceIn(1, 100), output)
        }

        if (rotatedBitmap !== resizedBitmap) rotatedBitmap.recycle()
        if (resizedBitmap !== bitmap) resizedBitmap.recycle()
        bitmap.recycle()

        if (!compressedFile.exists() || compressedFile.length() == 0L) {
            compressedFile.delete()
            return false
        }

        if (!compressedFile.renameTo(file)) {
            compressedFile.copyTo(file, overwrite = true)
            compressedFile.delete()
        }
        return true
    }

    fun deleteImageIfEmpty(file: File?) {
        if (file != null && file.exists() && file.length() == 0L) {
            file.delete()
        }
    }

    private fun calculateInSampleSize(width: Int, height: Int, maxSize: Int): Int {
        var sampleSize = 1
        while ((width / sampleSize) > maxSize || (height / sampleSize) > maxSize) {
            sampleSize *= 2
        }
        return sampleSize
    }

    private fun Bitmap.scaleToMaxSize(maxSize: Int): Bitmap {
        val largestSide = maxOf(width, height)
        if (largestSide <= maxSize) return this

        val scale = maxSize.toFloat() / largestSide
        return Bitmap.createScaledBitmap(
            this,
            (width * scale).toInt().coerceAtLeast(1),
            (height * scale).toInt().coerceAtLeast(1),
            true,
        )
    }

    private fun Bitmap.rotateToFileOrientation(file: File): Bitmap {
        val degrees = when (
            ExifInterface(file.absolutePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
        ) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        if (degrees == 0f) return this

        val matrix = Matrix().apply { postRotate(degrees) }
        return Bitmap.createBitmap(this, 0, 0, width, height, matrix, true)
    }

    private fun localNamedImage(
        context: Context,
        directoryName: String,
        fileName: String,
    ): LocalImage {
        val directory = File(context.getExternalFilesDir(null), directoryName)
        if (!directory.exists()) {
            directory.mkdirs()
        }

        val file = File(directory, fileName)
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
        return LocalImage(uri = uri, file = file)
    }

    private fun String.sanitizeFileName(): String =
        replace(Regex("[^A-Za-z0-9._-]"), "_")

    private const val DIARY_COVERS_DIRECTORY = "Pictures/diary_covers"
    private const val PAGE_IMAGES_DIRECTORY = "Pictures/page_images"
    private const val AVATARS_DIRECTORY = "Pictures/avatars"
    private const val MAX_IMAGE_SIZE_PX = 1600
    private const val JPEG_QUALITY = 82
}
