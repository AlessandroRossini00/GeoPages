package it.unipi.a.rossini6.geopages.ui.map
/**
 * Modello gia preparato per la UI, con valori formattati o flag pronti per il rendering.
 */
data class DiaryMarkerUiModel(
    val diaryId: String,
    val title: String,
    val subtitle: String,
    val coverImageUri: String?,
    val latitude: Double,
    val longitude: Double
)
