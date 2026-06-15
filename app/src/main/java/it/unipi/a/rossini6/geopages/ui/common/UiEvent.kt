package it.unipi.a.rossini6.geopages.ui.common

sealed interface UiEvent {
    data class ShowSnackbar(val message: UiText) : UiEvent
    data class ShowMessage(val message: String) : UiEvent
    data object NavigateBack : UiEvent
    data object SaveCompleted : UiEvent
}
