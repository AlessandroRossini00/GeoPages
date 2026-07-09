package it.unipi.a.rossini6.geopages.data.repository

import it.unipi.a.rossini6.geopages.domain.repository.AuthRepository

/**
 * Implementazione nulla dell'autenticazione remota.
 *
 * Mantiene stabile il contratto del dominio quando l'app lavora in modalità solo locale:
 * i use case possono dipendere da `AuthRepository` senza conoscere se Supabase è attivo.
 *
 * @sideEffects nessuno
 * @threadSafety stateless; sicura da condividere tra coroutine
 */
class LocalAuthRepository : AuthRepository {
    /**
     * Indica ai use case che questa implementazione non può validare sessioni remote.
     */
    override val isRemoteAuthAvailable: Boolean = false

    /**
     * Indica che non esiste una sessione remota validabile.
     *
     * @return sempre `false`, perché questa implementazione non parla con un provider remoto
     * @sideEffects nessuno
     * @threadSafety sicura; non mantiene stato mutabile
     */
    override suspend fun hasRemoteSession(): Boolean = false

    /**
     * No-op per login email/password in modalità locale.
     *
     * La funzione esiste per mantenere lo stesso contratto dell'implementazione remota,
     * ma non deve creare sessioni fittizie.
     *
     * @param email ignorata in modalità locale
     * @param password ignorata in modalità locale
     * @sideEffects nessuno
     * @threadSafety sicura; non mantiene stato mutabile
     */
    override suspend fun signIn(email: String, password: String) = Unit

    /**
     * No-op per registrazione remota in modalità locale.
     *
     * I profili locali vengono gestiti dal repository profili; qui non si crea alcun
     * account remoto perché la variante locale serve solo a far funzionare l'app offline.
     *
     * @param email ignorata in modalità locale
     * @param password ignorata in modalità locale
     * @param username ignorato in modalità locale
     * @sideEffects nessuno
     * @threadSafety sicura; non mantiene stato mutabile
     */
    override suspend fun signUp(email: String, password: String, username: String) = Unit

    /**
     * No-op per login Google in modalità locale.
     *
     * @sideEffects nessuno
     * @threadSafety sicura; non mantiene stato mutabile
     */
    override suspend fun signInWithGoogle() = Unit

    /**
     * No-op per login Google tramite ID token in modalità locale.
     *
     * @param idToken ignorato in modalità locale
     * @sideEffects nessuno
     * @threadSafety sicura; non mantiene stato mutabile
     */
    override suspend fun signInWithGoogleIdToken(idToken: String) = Unit

    /**
     * No-op per logout remoto in modalità locale.
     *
     * @sideEffects nessuno
     * @threadSafety sicura; non mantiene stato mutabile
     */
    override suspend fun signOut() = Unit
}
