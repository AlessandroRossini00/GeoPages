package it.unipi.a.rossini6.geopages.core.media

import android.content.Context
import android.media.MediaPlayer
import android.net.Uri
import androidx.core.net.toUri

/**
 * Piccolo wrapper per la riproduzione audio delle pagine.
 *
 * Il player mantiene una sola riproduzione attiva alla volta e rilascia sempre
 * le risorse native quando l'audio termina o viene sostituito.
 */
class AudioPlayer(
    private val context: Context,
) {
    private var player: MediaPlayer? = null

    /**
     * Riproduce un file audio indicato da URI.
     *
     * Prima di aprire il nuovo audio rilascia quello precedente per evitare
     * sovrapposizioni e leak di [MediaPlayer].
     *
     * @param uriString URI serializzato del contenuto media da aprire.
     * @param onCompletion Callback opzionale eseguita al termine della riproduzione audio.
     * @return true se il player è stato preparato e avviato correttamente.
     */
    fun play(uriString: String, onCompletion: (() -> Unit)? = null): Boolean {
        release()
        return runCatching {
            player = MediaPlayer().apply {
                setDataSource(context, uriString.toUri())
                setOnCompletionListener {
                    this@AudioPlayer.release()
                    onCompletion?.invoke()
                }
                prepare()
                start()
            }
        }.isSuccess
    }

    /**
     * Rilascia il player corrente.
     *
     * Deve essere chiamata dal lifecycle della schermata per liberare risorse native.
     */
    fun release() {
        player?.release()
        player = null
    }
}
