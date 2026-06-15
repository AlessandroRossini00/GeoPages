package it.unipi.a.rossini6.geopages.ui.favorites

data class FavoritePageUiModel(
    val pageId: String,
    val diaryId: String,
    val dateText: String,
    val previewText: String,
    val authorText: String,
    val hasImage: Boolean,
    val hasAudio: Boolean,
)
