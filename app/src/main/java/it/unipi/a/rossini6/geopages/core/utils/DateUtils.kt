package it.unipi.a.rossini6.geopages.core.utils

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
/**
 * Oggetto singleton che fornisce utility piccole e riusabili senza dipendenze Android complesse.
 */
object DateUtils {
    private const val STORAGE_DATE_PATTERN = "yyyy-MM-dd"
    private const val UI_TIMESTAMP_PATTERN = "dd/MM/yyyy HH:mm"

    fun todayDateString(): String =
        SimpleDateFormat(STORAGE_DATE_PATTERN, Locale.getDefault()).format(Date())

    fun formatTimestampForUi(timestamp: Long): String =
        SimpleDateFormat(UI_TIMESTAMP_PATTERN, Locale.getDefault()).format(Date(timestamp))
}
