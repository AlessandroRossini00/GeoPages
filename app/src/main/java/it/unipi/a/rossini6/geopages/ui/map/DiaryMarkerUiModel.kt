package it.unipi.a.rossini6.geopages.ui.map

data class DiaryMarkerUiModel(
    val diaryId: String,
    val title: String,
    val subtitle: String,
    val coverImageUri: String?,
    val latitude: Double,
    val longitude: Double
)
