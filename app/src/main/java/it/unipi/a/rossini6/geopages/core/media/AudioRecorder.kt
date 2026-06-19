package it.unipi.a.rossini6.geopages.core.media

import android.content.Context
import android.os.Build
import android.media.MediaRecorder
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
/**
 * Audio Recorder gestisce file locali e riproduzione/registrazione dei media creati nell app.
 */
class AudioRecorder(
    private val context: Context,
) {
    data class LocalAudio(
        val uri: Uri,
        val file: File,
    )

    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null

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

    //TODO : sostituire MediaRecorder con recorder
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

    fun stopAndDiscard() {
        recorder?.let { activeRecorder ->
            runCatching { activeRecorder.stop() }
            activeRecorder.release()
        }
        recorder = null
        outputFile?.delete()
        outputFile = null
    }

    //TODO : Cambiare impostazione di questa funzione
    private fun createMediaRecorder(): MediaRecorder =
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
