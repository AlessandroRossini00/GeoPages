package it.unipi.a.rossini6.geopages.ui.common

import android.content.Context
import androidx.annotation.StringRes

/**
 * Testo UI risolvibile solo quando è disponibile un `Context`.
 *
 * I ViewModel possono emettere testo dinamico o riferimenti a risorse senza dipendere
 * direttamente da Android. La conversione finale avviene nel Fragment/Activity, dove il
 * `Context` è già disponibile e legato al lifecycle corretto.
 */
sealed class UiText {

    /**
     * Testo già pronto da mostrare.
     *
     * @property value stringa finale prodotta dal chiamante
     */
    data class DynamicString(val value: String) : UiText()

    /**
     * Testo basato su una risorsa Android.
     *
     * @property resId identificativo della risorsa stringa
     * @property args argomenti opzionali da applicare alla risorsa formattata
     */
    class StringResource(
        @StringRes val resId: Int,
        val args: List<Any> = emptyList()
    ) : UiText()

    /**
     * Risolve il testo nel formato finale mostrabile dalla UI.
     *
     * @param context contesto Android usato per accedere alle risorse stringa
     * @return stringa pronta da mostrare
     * @sideEffects legge risorse Android quando il testo è una `StringResource`
     * @threadSafety chiamare dal thread UI o da un contesto in cui il `Context` è valido
     */
    fun asString(context: Context): String {
        return when (this) {
            is DynamicString -> value
            is StringResource -> context.getString(resId, *args.toTypedArray())
        }
    }
}
