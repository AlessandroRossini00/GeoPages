package it.unipi.a.rossini6.geopages.core.utils

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Utility per date usate da regole e UI.
 *
 * La data giornaliera è una stringa stabile perché partecipa al vincolo
 * "una pagina al giorno per diario e utente".
 */
object DateUtils {
    private const val STORAGE_DATE_PATTERN = "yyyy-MM-dd"
    private const val UI_TIMESTAMP_PATTERN = "dd/MM/yyyy HH:mm"

    /**
     * Restituisce la data corrente nel formato usato dal database e dai use case.
     *
     * @return Data locale di oggi nel formato `yyyy-MM-dd`.
     */
    fun todayDateString(): String =
        SimpleDateFormat(STORAGE_DATE_PATTERN, Locale.getDefault()).format(Date())

    /**
     * Converte un timestamp in una stringa leggibile per la UI.
     *
     * @param timestamp Millisecondi Unix da formattare.
     * @return Data e ora nel formato `dd/MM/yyyy HH:mm`.
     */
    fun formatTimestampForUi(timestamp: Long): String =
        SimpleDateFormat(UI_TIMESTAMP_PATTERN, Locale.getDefault()).format(Date(timestamp))
}
