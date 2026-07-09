package it.unipi.a.rossini6.geopages.ui.map

/**
 * Modello UI di un diario visualizzato come marker sulla mappa.
 *
 * Il ViewModel prepara titolo, sottotitolo e coordinate in anticipo, così il Fragment può
 * limitarsi a creare marker Google Maps senza conoscere regole di distanza o repository.
 *
 * @property diaryId identificativo del diario usato per aprire il dettaglio
 * @property title titolo mostrato nella info window del marker
 * @property subtitle distanza o coordinate già formattate per la UI
 * @property coverImageUri URI della cover usata per creare l'icona custom del marker
 * @property latitude latitudine del diario
 * @property longitude longitudine del diario
 * @sideEffects nessuno; modello immutabile
 * @threadSafety sicuro da condividere perché immutabile
 */
data class DiaryMarkerUiModel(
    val diaryId: String,
    val title: String,
    val subtitle: String,
    val coverImageUri: String?,
    val latitude: Double,
    val longitude: Double,
)
