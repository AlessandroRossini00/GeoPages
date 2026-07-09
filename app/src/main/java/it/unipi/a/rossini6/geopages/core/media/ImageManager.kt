package it.unipi.a.rossini6.geopages.core.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import androidx.core.graphics.scale

/**
 * Gestisce creazione, copia e normalizzazione dei file immagine locali.
 *
 * L'app non salva immagini come path assoluti nel database: crea file controllati
 * dall'app e li espone tramite [FileProvider], ottenendo URI `content://` sicuri
 * da passare a fotocamera, UI, MediaStore/Supabase upload e ImageView.
 *
 * Ci sono due tipi di file:
 * - file temporanei con timestamp, creati prima dello scatto quando l'id del dato
 *   potrebbe non esistere ancora;
 * - file stabili con id, usati come cache locale dopo download/sync remota.
 */
object ImageManager {

    /**
     * Riferimenti a un'immagine locale controllata dall'app.
     *
     * Tenere sia [uri] sia [file] evita conversioni fragili: l'URI serve alle API
     * Android che non devono vedere path privati, mentre il File serve per
     * compressione, cancellazione e upload dei byte.
     *
     * @property uri URI sicuro da passare a intent, CameraX o componenti UI.
     * @property file File fisico usato per compressione, upload o cleanup.
     */
    data class LocalImage(
        val uri: Uri,
        val file: File,
    )

    /**
     * Prepara un file temporaneo per la foto di copertina di un diario.
     *
     * @param context Contesto Android usato per accedere a risorse, file e servizi di sistema.
     * @return Immagine locale vuota pronta per ricevere lo scatto.
     */
    fun createDiaryCoverImage(context: Context): LocalImage {
        val directory = File(context.getExternalFilesDir(null), DIARY_COVERS_DIRECTORY)
        if (!directory.exists()) {
            directory.mkdirs()
        }

        // Il nome contiene un timestamp perché l'id del diario potrebbe non essere
        // ancora stato generato quando si apre la fotocamera.
        val file = File(directory, "diary_cover_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )

        return LocalImage(uri = uri, file = file)
    }

    /**
     * Prepara un file temporaneo per una foto associata a una pagina.
     *
     * @param context Contesto Android usato per accedere a risorse, file e servizi di sistema.
     * @return Immagine locale vuota pronta per ricevere lo scatto.
     */
    fun createPageImage(context: Context): LocalImage {
        val directory = File(context.getExternalFilesDir(null), PAGE_IMAGES_DIRECTORY)
        if (!directory.exists()) {
            directory.mkdirs()
        }

        // Anche l'immagine pagina nasce prima dell'inserimento in Room, quindi
        // ha un nome provvisorio basato sul tempo.
        val file = File(directory, "page_image_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )

        return LocalImage(uri = uri, file = file)
    }

    /**
     * Prepara un file temporaneo per l'avatar utente.
     *
     * @param context Contesto Android usato per accedere a risorse, file e servizi di sistema.
     * @return Immagine locale vuota pronta per ricevere lo scatto o una copia.
     */
    fun createAvatarImage(context: Context): LocalImage {
        val directory = File(context.getExternalFilesDir(null), AVATARS_DIRECTORY)
        if (!directory.exists()) {
            directory.mkdirs()
        }

        val file = File(directory, "avatar_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )

        return LocalImage(uri = uri, file = file)
    }

    /**
     * Restituisce il percorso locale per la copertina di un diario.
     *
     * È usato dopo la sincronizzazione per scaricare o sovrascrivere la copia locale
     * mantenendo un nome deterministico basato sull'id.
     *
     * @param context Contesto Android usato per accedere a risorse, file e servizi di sistema.
     * @param diaryId Identificativo del diario.
     * @return Immagine locale associata al diario.
     */
    fun localDiaryCoverImage(context: Context, diaryId: String): LocalImage =
        localNamedImage(
            context = context,
            directoryName = DIARY_COVERS_DIRECTORY,
            fileName = "diary_cover_${diaryId.sanitizeFileName()}.jpg",
        )

    /**
     * Restituisce il percorso locale per l'immagine di una pagina.
     *
     * @param context Contesto Android usato per accedere a risorse, file e servizi di sistema.
     * @param pageId Identificativo della pagina.
     * @return Immagine locale associata alla pagina.
     */
    fun localPageImage(context: Context, pageId: String): LocalImage =
        localNamedImage(
            context = context,
            directoryName = PAGE_IMAGES_DIRECTORY,
            fileName = "page_image_${pageId.sanitizeFileName()}.jpg",
        )

    // TODO : implementare la parte per vedere avatar nelle pagine e commenti
    /**
     * Restituisce il percorso locale stabile per l'avatar di un utente.
     *
     * @param context Contesto Android usato per accedere a risorse, file e servizi di sistema.
     * @param userId Identificativo stabile dell'utente.
     * @return Immagine locale associata al profilo.
     */
    fun localAvatarImage(context: Context, userId: String): LocalImage =
        localNamedImage(
            context = context,
            directoryName = AVATARS_DIRECTORY,
            fileName = "avatar_${userId.sanitizeFileName()}.jpg",
        )

    /**
     * Copia un'immagine profilo in un file controllato dall'app.
     *
     * Il metodo legge tramite `ContentResolver` perché l'URI sorgente può arrivare
     * da un provider esterno e non essere un normale path di filesystem.
     *
     * @param context Contesto Android usato per accedere a risorse, file e servizi di sistema.
     * @param sourceUri URI sorgente da cui copiare il contenuto nel file controllato dall'app.
     * @return Nuova immagine locale contenente i byte copiati.
     * @throws IllegalStateException se l'URI sorgente non è leggibile.
     */
    fun copyAvatarImage(context: Context, sourceUri: Uri): LocalImage {
        val avatarImage = createAvatarImage(context)
        // Non assumiamo mai che sourceUri sia un file path: potrebbe essere un
        // URI content:// di un provider Android. ContentResolver è il modo giusto
        // per leggerne i byte.
        context.contentResolver.openInputStream(sourceUri)?.use { input ->
            FileOutputStream(avatarImage.file).use { output ->
                input.copyTo(output)
            }
        } ?: error("Immagine profilo non leggibile.")
        return avatarImage
    }

    /**
     * Comprimi e ridimensiona un'immagine mantenendo il file originale come destinazione.
     *
     * La rotazione EXIF viene applicata prima del salvataggio perché molti scatti
     * da fotocamera salvano l'orientamento nei metadati invece che nei pixel.
     *
     * @param file File immagine da normalizzare.
     * @param maxSize Lato massimo in pixel dopo il ridimensionamento.
     * @param quality Qualità JPEG normalizzata tra 1 e 100.
     * @return true se il file è stato letto, compresso e riscritto correttamente.
     */
    fun compressImageFile(
        file: File,
        maxSize: Int = MAX_IMAGE_SIZE_PX,
        quality: Int = JPEG_QUALITY,
    ): Boolean {
        if (!file.exists() || file.length() == 0L) return false

        // Prima lettura "solo dimensioni": evita di caricare in memoria una foto
        // enorme solo per sapere quanto è grande.
        val options = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        BitmapFactory.decodeFile(file.absolutePath, options)
        if (options.outWidth <= 0 || options.outHeight <= 0) return false

        // Decodifica ridotta: BitmapFactory legge meno pixel già in ingresso,
        // riducendo memoria e rischio di OutOfMemoryError.
        val sampleSize = calculateInSampleSize(
            width = options.outWidth,
            height = options.outHeight,
            maxSize = maxSize,
        )
        val bitmap = BitmapFactory.Options()
            .apply { inSampleSize = sampleSize }
            .let { decodeOptions ->
                BitmapFactory.decodeFile(file.absolutePath, decodeOptions)
            } ?: return false

        val resizedBitmap = bitmap.scaleToMaxSize(maxSize)
        val rotatedBitmap = resizedBitmap.rotateToFileOrientation(file)
        val compressedFile = File(file.parentFile, "${file.nameWithoutExtension}_compressed.jpg")

        // Scriviamo prima su un file temporaneo: se la compressione fallisce,
        // non corrompiamo il file originale.
        FileOutputStream(compressedFile).use { output ->
            rotatedBitmap.compress(Bitmap.CompressFormat.JPEG, quality.coerceIn(1, 100), output)
        }

        // I Bitmap usano memoria nativa: ricicliamo solo quelli effettivamente
        // creati come copie, evitando di riciclare due volte lo stesso oggetto.
        if (rotatedBitmap !== resizedBitmap) rotatedBitmap.recycle()
        if (resizedBitmap !== bitmap) resizedBitmap.recycle()
        bitmap.recycle()

        if (!compressedFile.exists() || compressedFile.length() == 0L) {
            compressedFile.delete()
            return false
        }

        // Se renameTo fallisce su qualche filesystem, facciamo fallback con copia.
        if (!compressedFile.renameTo(file)) {
            compressedFile.copyTo(file, overwrite = true)
            compressedFile.delete()
        }
        return true
    }

    /**
     * Elimina un file immagine rimasto vuoto dopo un'acquisizione fallita.
     *
     * È una pulizia difensiva: evita che URI validi ma senza contenuto vengano
     * salvati nel database o mostrati nella UI.
     *
     * @param file File locale da verificare o rimuovere in modo difensivo.
     */
    fun deleteImageIfEmpty(file: File?) {
        if (file != null && file.exists() && file.length() == 0L) {
            file.delete()
        }
    }

    private fun calculateInSampleSize(width: Int, height: Int, maxSize: Int): Int {
        var sampleSize = 1
        // BitmapFactory lavora bene con potenze di due: 1, 2, 4, 8...
        // Il risultato è il primo fattore che porta entrambi i lati sotto maxSize.
        while ((width / sampleSize) > maxSize || (height / sampleSize) > maxSize) {
            sampleSize *= 2
        }
        return sampleSize
    }

    private fun Bitmap.scaleToMaxSize(maxSize: Int): Bitmap {
        val largestSide = maxOf(width, height)
        if (largestSide <= maxSize) return this

        val scale = maxSize.toFloat() / largestSide
        return this.scale(
            (width * scale).toInt().coerceAtLeast(1),
            (height * scale).toInt().coerceAtLeast(1),
        )
    }

    private fun Bitmap.rotateToFileOrientation(file: File): Bitmap {
        // Alcune fotocamere salvano i pixel "di lato" e indicano la rotazione
        // corretta nei metadati EXIF. Qui applichiamo quella rotazione ai pixel,
        // così preview, marker, upload e cache vedono tutti un'immagine già dritta.
        val degrees = when (
            ExifInterface(file.absolutePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
        ) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        if (degrees == 0f) return this

        val matrix = Matrix().apply { postRotate(degrees) }
        return Bitmap.createBitmap(this, 0, 0, width, height, matrix, true)
    }

    private fun localNamedImage(
        context: Context,
        directoryName: String,
        fileName: String,
    ): LocalImage {
        // Percorso deterministico usato per cache post-sync: se scarico due volte
        // la stessa immagine remota, sovrascrivo/riuso lo stesso file locale.
        val directory = File(context.getExternalFilesDir(null), directoryName)
        if (!directory.exists()) {
            directory.mkdirs()
        }

        val file = File(directory, fileName)
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
        return LocalImage(uri = uri, file = file)
    }

    private fun String.sanitizeFileName(): String =
        // Oggi gli id sono UUID, ma in futuro potrebbero arrivare chiavi remote
        // o valori con /, :, spazi o simboli. Nel nome file li sostituiamo per
        // evitare directory involontarie o caratteri non validi.
        replace(Regex("[^A-Za-z0-9._-]"), "_")

    private const val DIARY_COVERS_DIRECTORY = "Pictures/diary_covers"
    private const val PAGE_IMAGES_DIRECTORY = "Pictures/page_images"
    private const val AVATARS_DIRECTORY = "Pictures/avatars"
    private const val MAX_IMAGE_SIZE_PX = 1600
    private const val JPEG_QUALITY = 82
}
