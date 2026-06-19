package it.unipi.a.rossini6.geopages.ui.auth
/**
 * Stato immutabile osservato dalla schermata: raccoglie dati, loading ed eventuali errori.
 */
data class AuthUiState(
    val isLoading: Boolean = false,
    val isRemoteAuthAvailable: Boolean = false,
    val email: String = "",
    val password: String = "",
    val confirmPassword: String = "",
    val username: String = "",
    val errorMessage: String? = null,
    val successMessage: String? = null,
    val isAuthenticated: Boolean = false,
    val requiresProfileCompletion: Boolean = false,
)
