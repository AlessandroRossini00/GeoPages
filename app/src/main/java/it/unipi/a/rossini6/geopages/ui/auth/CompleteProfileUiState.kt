package it.unipi.a.rossini6.geopages.ui.auth

data class CompleteProfileUiState(
    val isLoading: Boolean = true,
    val username: String = "",
    val fullName: String = "",
    val birthDate: String = "",
    val avatarUri: String? = null,
    val errorMessage: String? = null,
    val isCompleted: Boolean = false,
)
