package it.unipi.a.rossini6.geopages.ui.auth
/**
 * Stato immutabile osservato dalla schermata: raccoglie dati, loading ed eventuali errori.
 */
data class CompleteProfileUiState(
    val isLoading: Boolean = true,
    val username: String = "",
    val fullName: String = "",
    val birthDate: String = "",
    val avatarUri: String? = null,
    val errorMessage: String? = null,
    val isCompleted: Boolean = false,
)
