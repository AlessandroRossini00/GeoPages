package it.unipi.a.rossini6.geopages.data.remote.supabase

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import it.unipi.a.rossini6.geopages.data.remote.dto.FavoriteDto
/**
 * Supabase Favorite Service isola le chiamate Supabase dietro un servizio dedicato.
 */
class SupabaseFavoriteService(
    private val client: SupabaseClient,
) {
    suspend fun getFavorites(): List<FavoriteDto> =
        client.from(TABLE_FAVORITES)
            .select()
            .decodeList<FavoriteDto>()

    suspend fun getFavoritesByUserId(userId: String): List<FavoriteDto> =
        client.from(TABLE_FAVORITES)
            .select {
                filter {
                    eq("user_id", userId)
                }
            }
            .decodeList<FavoriteDto>()

    suspend fun upsertFavorite(favorite: FavoriteDto) {
        client.from(TABLE_FAVORITES).upsert(favorite)
    }

    suspend fun deleteFavorite(userId: String, pageId: String) {
        client.from(TABLE_FAVORITES).delete {
            filter {
                eq("user_id", userId)
                eq("page_id", pageId)
            }
        }
    }

    private companion object {
        const val TABLE_FAVORITES = "favorites"
    }
}
