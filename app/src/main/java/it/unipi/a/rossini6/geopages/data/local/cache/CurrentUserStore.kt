package it.unipi.a.rossini6.geopages.data.local.cache

import android.content.Context
/**
 * Current User Store gestisce persistenza locale e stato necessario all uso offline.
 */
class CurrentUserStore(
    context: Context,
) {
    private val preferences = context.applicationContext.getSharedPreferences(
        PREFERENCES_NAME,
        Context.MODE_PRIVATE,
    )

    fun getCurrentUserId(): String? =
        preferences.getString(KEY_CURRENT_USER_ID, null)

    fun setCurrentUserId(userId: String) {
        preferences.edit()
            .putString(KEY_CURRENT_USER_ID, userId)
            .apply()
    }

    fun clear() {
        preferences.edit()
            .remove(KEY_CURRENT_USER_ID)
            .apply()
    }

    private companion object {
        const val PREFERENCES_NAME = "geopages_current_user"
        const val KEY_CURRENT_USER_ID = "current_user_id"
    }
}
