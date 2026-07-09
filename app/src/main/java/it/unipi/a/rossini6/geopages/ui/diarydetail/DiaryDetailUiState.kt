package it.unipi.a.rossini6.geopages.ui.diarydetail

import it.unipi.a.rossini6.geopages.ui.common.SyncStatusUiModel

/**
 * Stato renderizzato dalla schermata dettaglio diario.
 *
 * Contiene dati già pronti per XML/RecyclerView: il ViewModel converte dominio,
 * commenti, preferiti e stato sync in testo o flag che il Fragment può mostrare senza
 * conoscere repository e use case.
 *
 * @property isLoading indica caricamento iniziale del diario
 * @property diaryId identificativo del diario mostrato, `null` quando il diario non è disponibile
 * @property coverImageUri URI della cover del diario
 * @property titleText titolo o indirizzo già pronto per la UI
 * @property positionText distanza/posizione formattata rispetto all'utente
 * @property createdByText testo autore già risolto con nome profilo quando disponibile
 * @property createdAtText data di creazione formattata
 * @property pages timeline del diario pronta per l'adapter
 * @property syncStatus stato UI della sincronizzazione offline-first
 * @property errorMessage messaggio transitorio o errore bloccante da mostrare
 * @sideEffects nessuno; stato immutabile
 * @threadSafety sicuro da condividere perché immutabile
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
