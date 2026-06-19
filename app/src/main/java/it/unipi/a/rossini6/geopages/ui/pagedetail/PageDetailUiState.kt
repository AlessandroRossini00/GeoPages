package it.unipi.a.rossini6.geopages.ui.pagedetail

import it.unipi.a.rossini6.geopages.ui.common.SyncStatusUiModel
/**
 * Stato immutabile osservato dalla schermata: raccoglie dati, loading ed eventuali errori.
 */
data class PageDetailUiState(
    val isLoading: Boolean = false,
    val isSubmitting: Boolean = false,
    val pageId: String? = null,
    val dateText: String = "",
    val authorText: String = "",
    val text: String = "",
    val imageUri: String? = null,
    val audioUri: String? = null,
    val comments: List<CommentUiModel> = emptyList(),
    val commentDraft: String = "",
    val isFavorite: Boolean = false,
    val syncStatus: SyncStatusUiModel = SyncStatusUiModel(),
    val errorMessage: String? = null,
)
