package it.unipi.a.rossini6.geopages.core.location

sealed interface LocationResult {
    data class Success(val location: UserLocation) : LocationResult
    data object PermissionMissing : LocationResult
    data object ProviderDisabled : LocationResult
    data object Unavailable : LocationResult
}

