package it.unipi.a.rossini6.geopages.core.media

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream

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

    fun copyAvatarImage(context: Context, sourceUri: Uri): LocalImage {
        val avatarImage = createAvatarImage(context)
        context.contentResolver.openInputStream(sourceUri)?.use { input ->
            FileOutputStream(avatarImage.file).use { output ->
                input.copyTo(output)
            }
        } ?: error("Immagine profilo non leggibile.")
        return avatarImage
    }

    fun deleteImageIfEmpty(file: File?) {
        if (file != null && file.exists() && file.length() == 0L) {
            file.delete()
        }
    }

    private const val DIARY_COVERS_DIRECTORY = "Pictures/diary_covers"
    private const val PAGE_IMAGES_DIRECTORY = "Pictures/page_images"
    private const val AVATARS_DIRECTORY = "Pictures/avatars"
}
