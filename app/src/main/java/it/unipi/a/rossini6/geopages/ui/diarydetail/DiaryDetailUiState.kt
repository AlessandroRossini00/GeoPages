package it.unipi.a.rossini6.geopages.ui.diarydetail

import it.unipi.a.rossini6.geopages.ui.common.SyncStatusUiModel
/**
 * Stato immutabile osservato dalla schermata: raccoglie dati, loading ed eventuali errori.
 */
data class DiaryDetailUiState(
    val isLoading: Boolean = false,
    val diaryId: String? = null,
    val coverImageUri: String? = null,
    val titleText: String = "",
    val positionText: String = "",
    val createdByText: String = "",
    val createdAtText: String = "",
    val pages: List<DiaryPageUiModel> = emptyList(),
    val syncStatus: SyncStatusUiModel = SyncStatusUiModel(),
    val errorMessage: String? = null,
)
