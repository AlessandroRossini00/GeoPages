package it.unipi.a.rossini6.geopages.data.remote.supabase

import android.content.Context
import android.net.Uri
import it.unipi.a.rossini6.geopages.core.media.ImageManager
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.storage.storage
import io.ktor.http.ContentType
import java.io.FileOutputStream
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
/**
 * Supabase Storage Service isola le chiamate Supabase dietro un servizio dedicato.
 */
class SupabaseStorageService(
    private val context: Context,
    private val client: SupabaseClient,
) {
    suspend fun uploadAvatar(userId: String, avatarUri: String): String =
        uploadImage(
            bucketName = BUCKET_AVATARS,
            path = "$userId/avatar.jpg",
            imageUri = avatarUri,
            errorMessage = "Foto profilo non leggibile.",
        )

    suspend fun uploadDiaryCover(userId: String, diaryId: String, coverImageUri: String): String =
        uploadImage(
            bucketName = BUCKET_DIARY_COVERS,
            path = "$userId/$diaryId/cover.jpg",
            imageUri = coverImageUri,
            errorMessage = "Foto copertina non leggibile.",
        )

    suspend fun uploadPageImage(userId: String, pageId: String, imageUri: String): String =
        uploadImage(
            bucketName = BUCKET_PAGE_IMAGES,
            path = "$userId/$pageId/image.jpg",
            imageUri = imageUri,
            errorMessage = "Foto pagina non leggibile.",
        )

    suspend fun downloadDiaryCover(diaryId: String, coverImageUrl: String): String =
        withContext(Dispatchers.IO) {
            if (!coverImageUrl.startsWith("http://") && !coverImageUrl.startsWith("https://")) {
                return@withContext coverImageUrl
            }

            val localImage = ImageManager.localDiaryCoverImage(context, diaryId)
            if (localImage.file.exists() && localImage.file.length() > 0L) {
                return@withContext localImage.uri.toString()
            }

            URL(coverImageUrl).openStream().use { input ->
                FileOutputStream(localImage.file).use { output ->
                    input.copyTo(output)
                }
            }
            localImage.uri.toString()
        }

    suspend fun downloadPageImage(pageId: String, imageUrl: String): String =
        withContext(Dispatchers.IO) {
            if (!imageUrl.startsWith("http://") && !imageUrl.startsWith("https://")) {
                return@withContext imageUrl
            }

            val localImage = ImageManager.localPageImage(context, pageId)
            if (localImage.file.exists() && localImage.file.length() > 0L) {
                return@withContext localImage.uri.toString()
            }

            URL(imageUrl).openStream().use { input ->
                FileOutputStream(localImage.file).use { output ->
                    input.copyTo(output)
                }
            }
            localImage.uri.toString()
        }

    private suspend fun uploadImage(
        bucketName: String,
        path: String,
        imageUri: String,
        errorMessage: String,
    ): String {
        // Se il valore e gia remoto, non ricarichiamo lo stesso file:
        // questo rende idempotenti i retry della sincronizzazione.
        if (imageUri.startsWith("http://") || imageUri.startsWith("https://")) {
            return imageUri
        }

        // Le foto nascono come content/file URI locali: leggiamo i byte tramite
        // ContentResolver cosi funziona sia con FileProvider sia con URI interni.
        val bytes = withContext(Dispatchers.IO) {
            context.contentResolver.openInputStream(Uri.parse(imageUri))?.use { input ->
                input.readBytes()
            }
        } ?: error(errorMessage)

        val bucket = client.storage.from(bucketName)
        bucket.upload(path = path, data = bytes) {
            upsert = true
            contentType = ContentType.Image.JPEG
        }
        return bucket.publicUrl(path)
    }

    private companion object {
        const val BUCKET_AVATARS = "avatars"
        const val BUCKET_DIARY_COVERS = "diary-covers"
        const val BUCKET_PAGE_IMAGES = "page-images"
    }
}
