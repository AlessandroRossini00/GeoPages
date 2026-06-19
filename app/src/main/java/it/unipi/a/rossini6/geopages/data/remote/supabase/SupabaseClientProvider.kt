package it.unipi.a.rossini6.geopages.data.remote.supabase

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.ExternalAuthAction
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.storage.Storage
/**
 * Componente DI manuale che isola le chiamate Supabase dietro un servizio dedicato.
 * Centralizza la creazione delle dipendenze senza introdurre framework esterni.
 */
class SupabaseClientProvider(
    private val supabaseUrl: String,
    private val supabaseAnonKey: String,
) {
    val client: SupabaseClient by lazy {
        createSupabaseClient(
            supabaseUrl = supabaseUrl,
            supabaseKey = supabaseAnonKey,
        ) {
            install(Auth) {
                scheme = AUTH_DEEPLINK_SCHEME
                host = AUTH_DEEPLINK_HOST

                defaultExternalAuthAction = ExternalAuthAction.CustomTabs()
            }


            install(Postgrest)
            install(Storage)
        }
    }

    companion object {
        fun isConfigured(supabaseUrl: String, supabaseAnonKey: String): Boolean =
            supabaseUrl.isNotBlank() &&
                supabaseAnonKey.isNotBlank() &&
                supabaseUrl != "DEFAULT_SUPABASE_URL" &&
                supabaseAnonKey != "DEFAULT_SUPABASE_ANON_KEY"

        const val AUTH_DEEPLINK_SCHEME = "it.unipi.a.rossini6.geopages"
        const val AUTH_DEEPLINK_HOST = "auth-callback"
        const val AUTH_DEEPLINK_URL = "$AUTH_DEEPLINK_SCHEME://$AUTH_DEEPLINK_HOST"
    }
}
