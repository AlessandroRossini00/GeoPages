package it.unipi.a.rossini6.geopages.data.remote.supabase

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.ExternalAuthAction
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.storage.Storage

/**
 * Provider manuale del client Supabase condiviso dall'app.
 *
 * Centralizza URL, anon key e plugin installati per evitare configurazioni divergenti tra
 * servizi Auth, database remoto e Storage. Il provider non contiene logica applicativa:
 * espone solo il client infrastrutturale usato dal data layer.
 *
 * @param supabaseUrl endpoint pubblico del progetto Supabase da usare per Auth, PostgREST e Storage
 * @param supabaseAnonKey chiave pubblica anon del progetto Supabase, adatta al client mobile
 * perché autorizzata dalle policy RLS e non da privilegi amministrativi
 * @sideEffects nessuno durante la costruzione dell'istanza; il client viene creato solo alla
 * prima lettura della proprietà `client`
 * @threadSafety non mantiene stato mutabile applicativo; l'inizializzazione lazy del client
 * è sincronizzata dal runtime Kotlin
 */
class SupabaseClientProvider(
    private val supabaseUrl: String,
    private val supabaseAnonKey: String,
) {
    /**
     * Client Supabase condiviso e inizializzato al primo utilizzo.
     *
     * `lazy` evita di creare connessioni e plugin remoti quando l'app sta lavorando solo
     * in locale o quando la configurazione Supabase non è disponibile.
     *
     * @return client Supabase configurato con i plugin necessari ai servizi remoti dell'app:
     * Auth per autenticazione, PostgREST per tabelle e Storage per media
     * @throws IllegalArgumentException se URL o anon key non sono accettati dalla libreria Supabase
     * durante la creazione del client
     * @sideEffects alla prima lettura crea il client, registra i plugin Supabase e prepara la
     * configurazione del flusso OAuth
     * @threadSafety sicura per accessi concorrenti; il delegate `lazy` standard crea una sola
     * istanza condivisa
     */
    val client: SupabaseClient by lazy {
        createSupabaseClient(
            supabaseUrl = supabaseUrl,
            supabaseKey = supabaseAnonKey,
        ) {
            install(Auth) {
                // Il deep link deve coincidere con intent-filter Android e configurazione OAuth:
                // se cambia in un solo punto, il ritorno dal provider non raggiunge l'app.
                scheme = AUTH_DEEPLINK_SCHEME
                host = AUTH_DEEPLINK_HOST

                // Custom Tabs mantiene il flusso OAuth nel browser sicuro del sistema senza
                // incorporare credenziali dentro una WebView gestita dall'app.
                defaultExternalAuthAction = ExternalAuthAction.CustomTabs()
            }

            install(Postgrest)
            install(Storage)
        }
    }

    companion object {
        /**
         * Verifica se la configurazione Supabase può essere usata per creare il client.
         *
         * Il controllo esclude sia valori vuoti sia placeholder lasciati nel progetto:
         * tentare una connessione con quei valori produrrebbe errori di rete poco chiari
         * e renderebbe più difficile distinguere app offline da app non configurata.
         *
         * @param supabaseUrl endpoint pubblico letto dalla configurazione dell'app
         * @param supabaseAnonKey chiave anon pubblica letta dalla configurazione dell'app
         * @return `true` se entrambi i valori sembrano realmente configurati, `false` se
         * mancano o sono ancora placeholder di sviluppo
         * @sideEffects nessuno
         * @threadSafety pura; non legge né modifica stato condiviso
         */
        fun isConfigured(supabaseUrl: String, supabaseAnonKey: String): Boolean =
            supabaseUrl.isNotBlank() &&
                supabaseAnonKey.isNotBlank() &&
                supabaseUrl != "DEFAULT_SUPABASE_URL" &&
                supabaseAnonKey != "DEFAULT_SUPABASE_ANON_KEY"

        /**
         * Schema del deep link registrato nell'intent-filter Android per il ritorno OAuth.
         *
         * Deve rimanere allineato alla configurazione Auth del client e al manifest: se uno
         * dei tre punti cambia da solo, il provider esterno completa il login ma Android non
         * riconsegna il callback all'app.
         */
        const val AUTH_DEEPLINK_SCHEME = "it.unipi.a.rossini6.geopages"

        /**
         * Host del deep link usato come callback dopo il login con provider esterni.
         *
         * Tenerlo separato dallo schema rende esplicito il contratto del callback e riduce il
         * rischio di costruire URL OAuth diversi tra manifest, Supabase e client mobile.
         */
        const val AUTH_DEEPLINK_HOST = "auth-callback"

        /**
         * URL completo di callback usato dal flusso OAuth Supabase.
         *
         * Viene derivato dalle due costanti precedenti per avere un solo punto di verità:
         * chi modifica schema o host aggiorna automaticamente anche l'URL completo.
         */
        const val AUTH_DEEPLINK_URL = "$AUTH_DEEPLINK_SCHEME://$AUTH_DEEPLINK_HOST"
    }
}
