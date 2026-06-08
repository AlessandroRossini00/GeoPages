package it.unipi.a.rossini6.geopages.data.remote.supabase

import android.content.Context
import android.net.Uri
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.storage.storage
import io.ktor.http.ContentType

class SupabaseStorageService(
    private val context: Context,
    private val client: SupabaseClient,
) {
    suspend fun uploadAvatar(userId: String, avatarUri: String): String {
        if (avatarUri.startsWith("http://") || avatarUri.startsWith("https://")) {
            return avatarUri
        }

        val bytes = context.contentResolver.openInputStream(Uri.parse(avatarUri))?.use { input ->
            input.readBytes()
        } ?: error("Foto profilo non leggibile.")

        val path = "$userId/avatar.jpg"
        val bucket = client.storage.from(BUCKET_AVATARS)
        bucket.upload(path = path, data = bytes) {
            upsert = true
            contentType = ContentType.Image.JPEG
        }
        return bucket.publicUrl(path)
    }

    private companion object {
        const val BUCKET_AVATARS = "avatars"
    }
}
