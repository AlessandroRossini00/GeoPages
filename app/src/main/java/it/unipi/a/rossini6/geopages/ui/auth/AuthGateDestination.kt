package it.unipi.a.rossini6.geopages.ui.auth

/**
 * Destinazione iniziale calcolata dal gate di autenticazione.
 *
 * Il gate separa la scelta di navigazione dall'Activity: prima controlla se esiste un
 * profilo, poi decide se mostrare auth, completamento profilo o app principale.
 */
enum class AuthGateDestination {
    /** Nessun profilo disponibile: l'utente deve autenticarsi o registrarsi. */
    Auth,

    /** Profilo esistente ma incompleto: l'utente deve completare onboarding. */
    CompleteProfile,

    /** Profilo completo: l'utente può entrare nell'app principale. */
    Main,
}
