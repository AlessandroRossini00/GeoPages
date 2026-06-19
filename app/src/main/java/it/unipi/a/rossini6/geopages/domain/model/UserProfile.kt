package it.unipi.a.rossini6.geopages.domain.model
/**
 * Modello di dominio User Profile: rappresenta dati puliti usati da use case e UI.
 */
data class UserProfile(
    val id: String,
    val username: String,
    val fullName: String?,
    val birthDate: String?,
    val avatarUri: String?,
    val createdAt: Long,
) {
    val isComplete: Boolean
        get() = username.isNotBlank() &&
            !fullName.isNullOrBlank() &&
            !birthDate.isNullOrBlank() &&
            !avatarUri.isNullOrBlank()
}
