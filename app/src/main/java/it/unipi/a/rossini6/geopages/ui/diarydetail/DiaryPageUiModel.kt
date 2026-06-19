package it.unipi.a.rossini6.geopages.ui.diarydetail
/**
 * Modello gia preparato per la UI, con valori formattati o flag pronti per il rendering.
 */
data class DiaryPageUiModel(
    val pageId: String,
    val dateText: String,
    val authorName: String,
    val text: String,
    val hasImage: Boolean,
    val hasAudio: Boolean,
    val commentCountText: String,
    val isFavorite: Boolean,
)
