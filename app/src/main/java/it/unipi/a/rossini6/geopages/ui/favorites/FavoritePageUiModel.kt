package it.unipi.a.rossini6.geopages.ui.favorites
/**
 * Modello gia preparato per la UI, con valori formattati o flag pronti per il rendering.
 */
data class FavoritePageUiModel(
    val pageId: String,
    val diaryId: String,
    val dateText: String,
    val previewText: String,
    val authorText: String,
    val hasImage: Boolean,
    val hasAudio: Boolean,
)
