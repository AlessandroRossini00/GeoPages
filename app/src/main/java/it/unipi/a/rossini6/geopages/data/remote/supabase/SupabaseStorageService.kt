package it.unipi.a.rossini6.geopages.data.remote.supabase

import android.content.Context
import android.net.Uri
import androidx.core.net.toUri
import it.unipi.a.rossini6.geopages.core.media.ImageManager
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.storage.storage
import io.ktor.http.ContentType
import java.io.File
import java.io.FileOutputStream
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Gestisce il passaggio dei media tra il telefono e Supabase Storage.
 *
 * Nell'app, foto e audio nascono come URI locali Android. Quegli URI funzionano solo sul
 * dispositivo che li ha creati, quindi non possono essere salvati nel database remoto.
 * Prima della sincronizzazione questo service carica il file su Supabase e restituisce un
 * URL remoto utilizzabile anche dagli altri utenti.
 *
 * Quando invece un altro dispositivo scarica dati da Supabase, succede il contrario:
 * riceve un URL remoto, lo scarica nella cache privata dell'app e restituisce un URI locale
 * che ImageView, marker mappa e MediaPlayer possono usare.
 *
 * @param context contesto applicativo necessario per aprire URI Android, accedere alla cache
 * locale e generare URI FileProvider
 * @param client client Supabase condiviso da usare per accedere ai bucket Storage
 * @sideEffects può leggere file locali, scaricare file remoti, scrivere nella cache privata
 * dell'app e creare o sostituire oggetti nei bucket Supabase Storage
 * @threadSafety non mantiene stato mutabile interno; chiamate concorrenti su path diversi sono
 * indipendenti, mentre sullo stesso path prevale l'ultimo upload completato
 */
class SupabaseStorageService(
    private val context: Context,
    private val client: SupabaseClient,
) {
    /**
     * Carica su Supabase l'avatar di un utente.
     *
     * Ogni utente ha un solo avatar corrente. Per questo il path remoto dipende solo da
     * `userId`: se l'upload viene ritentato, viene aggiornato lo stesso file invece di
     * creare copie multiple dello stesso avatar.
     *
     * @param userId identificativo dell'utente proprietario dell'avatar
     * @param avatarUri URI Android locale da caricare, oppure URL remoto da riusare senza nuovo upload
     * @return URL pubblico Supabase da salvare nel profilo utente remoto
     * @throws IllegalStateException se l'URI locale non può essere aperto dal `ContentResolver`
     * @throws io.github.jan.supabase.exceptions.HttpRequestException se Supabase Storage rifiuta
     * l'upload o la richiesta non arriva al server
     * @sideEffects può leggere un media locale e creare o sostituire un oggetto nel bucket `avatars`
     * @threadSafety sicura per utenti diversi; sullo stesso avatar prevale l'ultimo upload completato
     */
    suspend fun uploadAvatar(userId: String, avatarUri: String): String =
        uploadImage(
            bucketName = BUCKET_AVATARS,
            path = "$userId/avatar.jpg",
            imageUri = avatarUri,
            errorMessage = "Foto profilo non leggibile.",
        )

    /**
     * Carica su Supabase la foto di copertina di un diario.
     *
     * La cover deve essere visibile da tutti i dispositivi, quindi non possiamo salvare
     * nel database remoto l'URI locale prodotto dalla fotocamera. Il path usa `userId` e
     * `diaryId` perché la cover appartiene a uno specifico diario creato da uno specifico
     * utente, e perché un retry della sync deve sovrascrivere lo stesso file.
     *
     * @param userId identificativo dell'utente che ha creato il diario e possiede il file
     * nello storage remoto
     * @param diaryId identificativo del diario a cui appartiene la cover
     * @param coverImageUri URI Android locale da caricare, oppure URL remoto da riusare senza nuovo upload
     * @return URL pubblico Supabase da salvare nel record remoto del diario
     * @throws IllegalStateException se l'URI locale non può essere aperto dal `ContentResolver`
     * @throws io.github.jan.supabase.exceptions.HttpRequestException se Supabase Storage rifiuta
     * l'upload o la richiesta non arriva al server
     * @sideEffects può leggere una foto locale e creare o sostituire un oggetto nel bucket `diary-covers`
     * @threadSafety sicura per diari diversi; sulla stessa cover prevale l'ultimo upload completato
     */
    suspend fun uploadDiaryCover(userId: String, diaryId: String, coverImageUri: String): String =
        uploadImage(
            bucketName = BUCKET_DIARY_COVERS,
            path = "$userId/$diaryId/cover.jpg",
            imageUri = coverImageUri,
            errorMessage = "Foto copertina non leggibile.",
        )

    /**
     * Carica su Supabase l'immagine opzionale di una pagina.
     *
     * Una pagina può essere creata offline con una foto locale. Quando torna la rete, il
     * repository usa questo metodo per trasformare quell'URI locale in un URL remoto da
     * salvare nella tabella `diary_pages`.
     *
     * Il path è stabile perché la stessa pagina non deve produrre più file remoti se la
     * sincronizzazione viene ritentata.
     *
     * @param userId identificativo dell'autore della pagina e proprietario del file nello storage remoto
     * @param pageId identificativo della pagina a cui appartiene l'immagine
     * @param imageUri URI Android locale da caricare, oppure URL remoto da riusare senza nuovo upload
     * @return URL pubblico Supabase da salvare nel campo immagine della pagina remota
     * @throws IllegalStateException se l'URI locale non può essere aperto dal `ContentResolver`
     * @throws io.github.jan.supabase.exceptions.HttpRequestException se Supabase Storage rifiuta
     * l'upload o la richiesta non arriva al server
     * @sideEffects può leggere una foto locale e creare o sostituire un oggetto nel bucket `page-images`
     * @threadSafety sicura per pagine diverse; sulla stessa immagine prevale l'ultimo upload completato
     */
    suspend fun uploadPageImage(userId: String, pageId: String, imageUri: String): String =
        uploadImage(
            bucketName = BUCKET_PAGE_IMAGES,
            path = "$userId/$pageId/image.jpg",
            imageUri = imageUri,
            errorMessage = "Foto pagina non leggibile.",
        )

    /**
     * Carica su Supabase l'audio associato a una pagina.
     *
     * Ogni pagina può avere al massimo un audio. Per questo il file viene salvato sempre
     * nello stesso path, costruito con `userId` e `pageId`.
     *
     * Questa scelta è importante per l'offline-first: se l'upload fallisce e viene
     * ritentato, il secondo tentativo aggiorna lo stesso file remoto invece di creare un
     * duplicato nello Storage.
     *
     * @param userId identificativo dell'autore della pagina e proprietario del file nello storage remoto
     * @param pageId identificativo della pagina a cui appartiene l'audio
     * @param audioUri URI Android locale da caricare, oppure URL remoto da riusare senza nuovo upload
     * @return URL pubblico Supabase da salvare nel campo audio della pagina remota
     * @throws IllegalStateException se l'URI locale non può essere aperto dal `ContentResolver`
     * @throws io.github.jan.supabase.exceptions.HttpRequestException se Supabase Storage rifiuta
     * l'upload o la richiesta non arriva al server
     * @sideEffects può leggere un audio locale e creare o sostituire un oggetto nel bucket `page-audio`
     * @threadSafety sicura per pagine diverse; sullo stesso audio prevale l'ultimo upload completato
     */
    suspend fun uploadPageAudio(userId: String, pageId: String, audioUri: String): String =
        uploadMedia(
            bucketName = BUCKET_PAGE_AUDIO,
            path = "$userId/$pageId/audio.m4a",
            mediaUri = audioUri,
            contentType = ContentType.parse("audio/mp4"),
            errorMessage = "Audio pagina non leggibile.",
        )

    /**
     * Scarica una cover remota e restituisce un URI locale.
     *
     * Quando un diario arriva da Supabase, la cover è un URL remoto. La UI però lavora con
     * URI Android locali, quindi il file viene scaricato nella cache privata dell'app.
     *
     * Se il valore è già locale, non viene modificato. Se il file era già stato scaricato,
     * viene riusata la copia in cache per evitare traffico inutile.
     *
     * @param diaryId identificativo del diario usato per scegliere il file di cache locale
     * @param coverImageUrl URL remoto Supabase da scaricare, oppure URI locale da restituire invariato
     * @return URI Android locale da salvare in Room e passare alla UI
     * @throws java.io.IOException se il download remoto fallisce o il file locale non può essere scritto
     * @sideEffects può scaricare una cover remota e creare o sostituire la copia nella cache privata dell'app
     * @threadSafety sicura per diari diversi; sulla stessa cover può vincere l'ultima scrittura completata
     */
    suspend fun downloadDiaryCover(diaryId: String, coverImageUrl: String): String =
        withContext(Dispatchers.IO) {
            if (!coverImageUrl.startsWith("http://") && !coverImageUrl.startsWith("https://")) {
                return@withContext coverImageUrl
            }

            val localImage = ImageManager.localDiaryCoverImage(context, diaryId)
            if (localImage.file.exists() && localImage.file.length() > 0L) {
                // La cover è già in cache: restituiamo lo stesso URI locale senza fare rete.
                return@withContext localImage.uri.toString()
            }

            URL(coverImageUrl).openStream().use { input ->
                FileOutputStream(localImage.file).use { output ->
                    input.copyTo(output)
                }
            }
            localImage.uri.toString()
        }

    /**
     * Scarica l'immagine remota di una pagina e restituisce un URI locale.
     *
     * La schermata della pagina non deve sapere se l'immagine è stata appena scattata sul
     * dispositivo o scaricata da Supabase. Questo metodo garantisce che, alla fine, la UI
     * riceva sempre un URI locale.
     *
     * @param pageId identificativo della pagina usato per scegliere il file di cache locale
     * @param imageUrl URL remoto Supabase da scaricare, oppure URI locale da restituire invariato
     * @return URI Android locale da salvare in Room e passare alla UI
     * @throws java.io.IOException se il download remoto fallisce o il file locale non può essere scritto
     * @sideEffects può scaricare un'immagine remota e creare o sostituire la copia nella cache privata dell'app
     * @threadSafety sicura per pagine diverse; sulla stessa immagine può vincere l'ultima scrittura completata
     */
    suspend fun downloadPageImage(pageId: String, imageUrl: String): String =
        withContext(Dispatchers.IO) {
            if (!imageUrl.startsWith("http://") && !imageUrl.startsWith("https://")) {
                return@withContext imageUrl
            }

            val localImage = ImageManager.localPageImage(context, pageId)
            if (localImage.file.exists() && localImage.file.length() > 0L) {
                // L'immagine è già disponibile localmente: evitiamo un download duplicato.
                return@withContext localImage.uri.toString()
            }

            URL(imageUrl).openStream().use { input ->
                FileOutputStream(localImage.file).use { output ->
                    input.copyTo(output)
                }
            }
            localImage.uri.toString()
        }

    /**
     * Scarica un audio remoto e restituisce un URI locale riproducibile.
     *
     * Supabase conserva un URL condivisibile tra dispositivi, ma la riproduzione Android è
     * più stabile quando `MediaPlayer` riceve un file locale esposto tramite FileProvider.
     * Per questo l'audio viene salvato nella cache privata prima di essere riprodotto.
     *
     * @param pageId identificativo della pagina usato per scegliere il file di cache locale
     * @param audioUrl URL remoto Supabase da scaricare, oppure URI locale da restituire invariato
     * @return URI Android locale riproducibile da `MediaPlayer`
     * @throws java.io.IOException se il download remoto fallisce o il file locale non può essere scritto
     * @sideEffects può scaricare un audio remoto e creare o sostituire la copia nella cache privata dell'app
     * @threadSafety sicura per pagine diverse; sullo stesso audio può vincere l'ultima scrittura completata
     */
    suspend fun downloadPageAudio(pageId: String, audioUrl: String): String =
        withContext(Dispatchers.IO) {
            if (!audioUrl.startsWith("http://") && !audioUrl.startsWith("https://")) {
                return@withContext audioUrl
            }

            val localAudio = localPageAudio(pageId)
            if (localAudio.file.exists() && localAudio.file.length() > 0L) {
                // L'audio è già in cache: restituiamo l'URI FileProvider senza riscaricarlo.
                return@withContext localAudio.uri.toString()
            }

            URL(audioUrl).openStream().use { input ->
                FileOutputStream(localAudio.file).use { output ->
                    input.copyTo(output)
                }
            }
            localAudio.uri.toString()
        }

    /**
     * Carica un'immagine usando sempre lo stesso content type.
     *
     * Avatar, cover e immagini delle pagine sono tutte trattate come JPEG. Tenere questa
     * scelta in un solo helper evita che in futuro un upload venga configurato in modo
     * diverso dagli altri senza motivo.
     *
     * @param bucketName bucket Supabase in cui salvare l'immagine
     * @param path path remoto stabile da riusare nei retry della sincronizzazione
     * @param imageUri URI Android locale da caricare, oppure URL remoto da restituire invariato
     * @param errorMessage messaggio applicativo da produrre quando l'URI locale non è leggibile
     * @return URL pubblico Supabase dell'immagine caricata o già disponibile
     * @throws IllegalStateException se l'URI locale non può essere aperto dal `ContentResolver`
     * @throws io.github.jan.supabase.exceptions.HttpRequestException se Supabase Storage rifiuta
     * l'upload o la richiesta non arriva al server
     * @sideEffects può leggere un'immagine locale e creare o sostituire un oggetto nel bucket indicato
     * @threadSafety sicura per path diversi; sullo stesso path prevale l'ultimo upload completato
     */
    private suspend fun uploadImage(
        bucketName: String,
        path: String,
        imageUri: String,
        errorMessage: String,
    ): String =
        uploadMedia(
            bucketName = bucketName,
            path = path,
            mediaUri = imageUri,
            contentType = ContentType.Image.JPEG,
            errorMessage = errorMessage,
        )

    /**
     * Converte un URI locale in URL Supabase, oppure restituisce l'URL se è già remoto.
     *
     * Questo è il punto più delicato del service: è qui che un file locale Android diventa
     * un riferimento remoto salvabile nel database. Tutti gli upload passano da qui così
     * immagini e audio seguono le stesse regole.
     *
     * Se `mediaUri` è già un URL remoto, non viene caricato di nuovo. Questo succede quando
     * una sync viene ritentata dopo che il record locale è già stato aggiornato con l'URL
     * Supabase.
     *
     * @param bucketName bucket Supabase in cui salvare il media
     * @param path path remoto stabile da riusare nei retry della sincronizzazione
     * @param mediaUri URI Android locale da caricare, oppure URL remoto da restituire invariato
     * @param contentType MIME type da associare all'oggetto su Supabase Storage
     * @param errorMessage messaggio applicativo da produrre quando l'URI locale non è leggibile
     * @return URL pubblico Supabase del media caricato o già disponibile
     * @throws IllegalStateException se l'URI locale non può essere aperto dal `ContentResolver`
     * @throws io.github.jan.supabase.exceptions.HttpRequestException se Supabase Storage rifiuta
     * l'upload o la richiesta non arriva al server
     * @sideEffects può leggere un file locale e creare o sostituire un oggetto nel bucket indicato
     * @threadSafety sicura per path diversi; sullo stesso path prevale l'ultimo upload completato
     */
    private suspend fun uploadMedia(
        bucketName: String,
        path: String,
        mediaUri: String,
        contentType: ContentType,
        errorMessage: String,
    ): String {
        // Se è già un URL remoto, il media è già stato caricato: ricaricarlo creerebbe solo
        // traffico inutile e potrebbe sovrascrivere un file valido senza motivo.
        if (mediaUri.startsWith("http://") || mediaUri.startsWith("https://")) {
            return mediaUri
        }

        // Non tutti gli URI Android corrispondono a un path filesystem leggibile. Il
        // ContentResolver è il punto corretto per aprire sia content:// sia file://.
        val bytes = withContext(Dispatchers.IO) {
            context.contentResolver.openInputStream(mediaUri.toUri())?.use { input ->
                input.readBytes()
            }
        } ?: error(errorMessage)

        val bucket = client.storage.from(bucketName)
        bucket.upload(path = path, data = bytes) {
            upsert = true
            this.contentType = contentType
        }
        return bucket.publicUrl(path)
    }

    /**
     * Prepara il file locale usato per salvare l'audio di una pagina.
     *
     * L'audio viene salvato in una directory privata dell'app: non serve chiedere permessi
     * di storage e il file può essere rimosso insieme ai dati dell'app. L'URI restituito è
     * quello del FileProvider, non il path reale, perché è il formato sicuro da passare ai
     * componenti Android.
     *
     * @param pageId identificativo della pagina usato per costruire un nome file stabile
     * @return file locale su cui scrivere l'audio e relativo URI FileProvider da usare fuori dal filesystem
     * @sideEffects può creare la directory privata degli audio pagina se non esiste ancora
     * @threadSafety sicura per pagine diverse; sulla stessa pagina più chiamate restituiscono la stessa destinazione locale
     */
    private fun localPageAudio(pageId: String): LocalAudio {
        val directory = File(context.getExternalFilesDir(null), PAGE_AUDIO_DIRECTORY)
        if (!directory.exists()) {
            directory.mkdirs()
        }

        val file = File(directory, "page_audio_${pageId.sanitizeFileName()}.m4a")
        val uri = androidx.core.content.FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
        return LocalAudio(uri = uri, file = file)
    }

    /**
     * Rende sicuro un id prima di usarlo nel nome di un file locale.
     *
     * Anche se oggi gli id sono UUID, questo metodo evita che in futuro caratteri non
     * validi o separatori di path finiscano dentro il nome del file. Così la cache locale
     * non dipende dal formato esatto degli id.
     *
     * @return stringa utilizzabile come singolo segmento di nome file, senza separatori di path
     * @sideEffects nessuno
     * @threadSafety pura; non legge né modifica stato condiviso
     */
    private fun String.sanitizeFileName(): String =
        replace(Regex("[^A-Za-z0-9._-]"), "_")

    /**
     * Tiene insieme il file audio locale e l'URI da usare fuori dal filesystem.
     *
     * Il download deve scrivere su `File`, mentre la riproduzione deve usare `Uri`.
     * Tenere entrambi nello stesso oggetto evita di ricostruire due volte la stessa
     * destinazione locale.
     */
    private data class LocalAudio(
        val uri: Uri,
        val file: File,
    )

    private companion object {
        /**
         * Bucket Supabase che contiene gli avatar dei profili utente.
         *
         * Gli avatar sono separati dagli altri media perché hanno regole di aggiornamento
         * diverse: ogni utente può sostituire il proprio avatar senza creare una nuova
         * risorsa applicativa.
         */
        const val BUCKET_AVATARS = "avatars"

        /**
         * Bucket Supabase che contiene le immagini di copertina dei diari.
         *
         * Le cover sono media obbligatori e identificano visivamente il diario sulla mappa.
         * Tenerle in un bucket dedicato rende più chiari permessi, policy e operazioni di
         * manutenzione rispetto alle immagini opzionali delle pagine.
         */
        const val BUCKET_DIARY_COVERS = "diary-covers"

        /**
         * Bucket Supabase che contiene le immagini opzionali associate alle pagine.
         *
         * Le immagini pagina sono contributi aggiuntivi rispetto al contenuto testuale.
         * Separarle dalle cover evita di mescolare media con importanza e ciclo di vita diversi.
         */
        const val BUCKET_PAGE_IMAGES = "page-images"

        /**
         * Bucket Supabase che contiene gli audio opzionali associati alle pagine.
         *
         * Gli audio vengono gestiti separatamente dalle immagini perché hanno content type,
         * dimensioni e modalità di fruizione diverse. Il path remoto usa `userId/pageId`
         * così i retry della sincronizzazione aggiornano lo stesso oggetto invece di
         * generare duplicati.
         */
        const val BUCKET_PAGE_AUDIO = "page-audio"

        /**
         * Directory privata dell'app usata come cache locale per audio scaricati da Supabase.
         *
         * La cache resta fuori dallo storage pubblico del dispositivo, quindi non richiede
         * permessi di lettura/scrittura esterni e può essere ricostruita partendo dagli URL
         * remoti salvati nei dati sincronizzati.
         */
        const val PAGE_AUDIO_DIRECTORY = "Music/page_audio"
    }
}
