package it.unipi.a.rossini6.geopages.core.media

import android.content.Context
import android.os.Build
import android.media.MediaRecorder
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File

/**
 * Incapsula la registrazione audio delle pagine.
 *
 * La classe mantiene il ciclo di vita di [MediaRecorder] lontano dai Fragment,
 * così la UI deve solo avviare, fermare o scartare una registrazione.
 */
class AudioRecorder(
    private val context: Context,
) {
    /**
     * Riferimenti a un file audio locale controllato dall'app.
     *
     * @property uri URI sicuro da condividere con UI o player.
     * @property file File fisico in cui [MediaRecorder] scrive la registrazione.
     */
    data class LocalAudio(
        val uri: Uri,
        val file: File,
    )

    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null

    /**
     * Prepara un file audio vuoto per una pagina.
     *
     * @return File locale pronto per essere usato come destinazione di registrazione.
     */
    fun createPageAudio(): LocalAudio {
        val directory = File(context.getExternalFilesDir(null), PAGE_AUDIO_DIRECTORY)
        if (!directory.exists()) {
            directory.mkdirs()
        }

        val file = File(directory, "page_audio_${System.currentTimeMillis()}.m4a")
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )

        return LocalAudio(uri = uri, file = file)
    }

    /**
     * Avvia una nuova registrazione audio.
     *
     * Ogni chiamata scarta eventuali registrazioni non concluse, così non restano
     * recorder attivi o file parziali quando l'utente riprova.
     *
     * @param audio File locale su cui scrivere l'audio.
     * @throws IllegalStateException se MediaRecorder fallisce durante `prepare` o `start`.
     */
    fun start(audio: LocalAudio) {
        stopAndDiscard()
        outputFile = audio.file
        recorder = createMediaRecorder().apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            setAudioSamplingRate(AUDIO_SAMPLING_RATE)
            setAudioEncodingBitRate(AUDIO_ENCODING_BIT_RATE)
            setOutputFile(audio.file.absolutePath)
            prepare()
            start()
        }
    }

    /**
     * Ferma la registrazione corrente e conserva il file prodotto.
     *
     * @return true se la registrazione è stata chiusa correttamente, false se non
     * c'era un recorder attivo o se `stop` ha fallito.
     */
    fun stop(): Boolean {
        val activeRecorder = recorder ?: return false
        return runCatching {
            activeRecorder.stop()
            true
        }.getOrDefault(false).also {
            activeRecorder.release()
            recorder = null
            outputFile = null
        }
    }

    /**
     * Ferma la registrazione corrente e rimuove il file parziale.
     *
     * È usata quando l'utente annulla o quando serve resettare lo stato prima di
     * una nuova registrazione.
     */
    fun stopAndDiscard() {
        recorder?.let { activeRecorder ->
            runCatching { activeRecorder.stop() }
            activeRecorder.release()
        }
        recorder = null
        outputFile?.delete()
        outputFile = null
    }

    private fun createMediaRecorder(): MediaRecorder =
        // Da Android S il costruttore con Context è quello preferito.
        // sotto S resta necessario il costruttore deprecato per compatibilità.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }

    companion object {
        private const val PAGE_AUDIO_DIRECTORY = "Music/page_audio"
        private const val AUDIO_SAMPLING_RATE = 44_100
        private const val AUDIO_ENCODING_BIT_RATE = 128_000
    }
}
