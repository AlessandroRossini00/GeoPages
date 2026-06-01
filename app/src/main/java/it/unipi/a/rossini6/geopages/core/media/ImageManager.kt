package it.unipi.a.rossini6.geopages.core.media

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File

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

    fun deleteImageIfEmpty(file: File?) {
        if (file != null && file.exists() && file.length() == 0L) {
            file.delete()
        }
    }

    private const val DIARY_COVERS_DIRECTORY = "Pictures/diary_covers"
    private const val PAGE_IMAGES_DIRECTORY = "Pictures/page_images"
}
