package it.unipi.a.rossini6.geopages.ui.common

import it.unipi.a.rossini6.geopages.domain.model.SyncStatus
/**
 * Modello gia preparato per la UI, con valori formattati o flag pronti per il rendering.
 */
data class SyncStatusUiModel(
    val pendingCount: Int = 0,
    val isOffline: Boolean = false,
    val isRefreshing: Boolean = false,
) {
    val shouldShow: Boolean
        get() = pendingCount > 0 || isOffline

    fun message(): String? =
        when {
            isOffline && pendingCount > 0 -> "Offline: $pendingCount elementi in attesa"
            isOffline -> "Offline: sincronizzo appena possibile"
            pendingCount == 1 -> "1 elemento da sincronizzare"
            pendingCount > 1 -> "$pendingCount elementi da sincronizzare"
            else -> null
        }
}

fun SyncStatus.toUiModel(): SyncStatusUiModel =
    SyncStatusUiModel(
        pendingCount = pendingCount,
        isOffline = isOffline,
        isRefreshing = isRefreshing,
    )
