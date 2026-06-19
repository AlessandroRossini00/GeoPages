package it.unipi.a.rossini6.geopages.core.media

import android.content.Context
import android.media.MediaPlayer
import android.net.Uri
/**
 * Audio Player gestisce file locali e riproduzione/registrazione dei media creati nell app.
 */
class AudioPlayer(
    private val context: Context,
) {
    private var player: MediaPlayer? = null

    fun play(uriString: String, onCompletion: (() -> Unit)? = null): Boolean {
        release()
        return runCatching {
            player = MediaPlayer().apply {
                setDataSource(context, Uri.parse(uriString))
                setOnCompletionListener {
                    this@AudioPlayer.release()
                    onCompletion?.invoke()
                }
                prepare()
                start()
            }
        }.isSuccess
    }

    fun release() {
        player?.release()
        player = null
    }
}
