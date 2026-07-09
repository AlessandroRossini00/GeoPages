package it.unipi.a.rossini6.geopages.ui.common

import it.unipi.a.rossini6.geopages.domain.model.SyncStatus

/**
 * Rappresentazione UI dello stato di sincronizzazione.
 *
 * Il modello separa il dominio dalla presentazione: `SyncStatus` contiene segnali puri,
 * mentre questo tipo decide quando mostrare il feedback e quale messaggio sintetico usare
 * nella UI.
 *
 * @property pendingCount numero di elementi locali ancora da sincronizzare
 * @property isOffline indica che la rete validata non è disponibile
 * @property isRefreshing indica che un refresh remoto è in corso
 * @sideEffects nessuno; modello immutabile
 * @threadSafety sicuro da condividere perché immutabile
 */
data class SyncStatusUiModel(
    val pendingCount: Int = 0,
    val isOffline: Boolean = false,
    val isRefreshing: Boolean = false,
) {
    /**
     * Indica se la UI deve mostrare un feedback di sync.
     *
     * Non mostriamo nulla quando non ci sono pending e il dispositivo è online, perché in
     * quel caso lo stato normale non richiede attenzione dell'utente.
     */
    val shouldShow: Boolean
        get() = pendingCount > 0 || isOffline

    /**
     * Costruisce il messaggio sintetico da mostrare all'utente.
     *
     * @return messaggio UI, oppure `null` quando non c'è nulla da comunicare
     * @sideEffects nessuno
     * @threadSafety stateless
     */
    fun message(): String? =
        when {
            isOffline && pendingCount > 0 -> "Offline: $pendingCount elementi in attesa"
            isOffline -> "Offline: sincronizzo appena possibile"
            pendingCount == 1 -> "1 elemento da sincronizzare"
            pendingCount > 1 -> "$pendingCount elementi da sincronizzare"
            else -> null
        }
}

/**
 * Converte lo stato di dominio nello stato pronto per il rendering.
 *
 * @return modello UI equivalente allo stato di sync ricevuto
 * @sideEffects nessuno
 * @threadSafety stateless
 */
fun SyncStatus.toUiModel(): SyncStatusUiModel =
    SyncStatusUiModel(
        pendingCount = pendingCount,
        isOffline = isOffline,
        isRefreshing = isRefreshing,
    )
