package it.unipi.a.rossini6.geopages.ui.pagedetail
/**
 * Modello gia preparato per la UI, con valori formattati o flag pronti per il rendering.
 */
data class CommentUiModel(
    val commentId: String,
    val authorText: String,
    val text: String,
    val createdAtText: String,
)
