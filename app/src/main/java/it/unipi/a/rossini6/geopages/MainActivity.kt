package it.unipi.a.rossini6.geopages

import android.content.Intent
import android.content.res.ColorStateList
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.navigation.findNavController
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.navOptions
import androidx.navigation.ui.AppBarConfiguration
import androidx.navigation.ui.navigateUp
import androidx.navigation.ui.setupActionBarWithNavController
import it.unipi.a.rossini6.geopages.data.remote.supabase.SupabaseClientProvider
import it.unipi.a.rossini6.geopages.databinding.ActivityMainBinding
import it.unipi.a.rossini6.geopages.ui.common.GlobalLoadingHost

/**
 * Activity principale dell'app.
 *
 * Ospita il NavHost, la bottom navigation custom, il loader globale e il rientro dai deep
 * link di autenticazione. Le schermate restano nei Fragment; questa Activity coordina solo
 * responsabilità condivise a livello applicativo.
 *
 * @sideEffects configura Navigation, aggiorna la bottom bar, gestisce deep link auth e sync
 * one-shot
 * @threadSafety usare sul main thread Android; il binding vive per l'intero lifecycle
 * dell'Activity
 */
class MainActivity : AppCompatActivity(), GlobalLoadingHost {

    private lateinit var binding: ActivityMainBinding
    private lateinit var appBarConfiguration: AppBarConfiguration
    private var pendingLoadingMessage: String? = null
    private var globalLoadingShownAtMillis: Long? = null
    private var isGlobalLoadingShowScheduled = false
    private var isGlobalLoadingHideScheduled = false
    private val showGlobalLoadingRunnable = Runnable {
        isGlobalLoadingShowScheduled = false
        applyPendingGlobalLoading()
    }
    private val hideGlobalLoadingRunnable = Runnable {
        isGlobalLoadingHideScheduled = false
        hideGlobalLoadingNow()
    }

    /**
     * Inizializza UI principale, navigazione e gestione deep link.
     *
     * Se l'Activity viene aperta dal callback OAuth, il loader globale viene preparato prima
     * dell'inflate per evitare un flash delle schermate di login durante la ricostruzione
     * sessione.
     *
     * @param savedInstanceState stato Android ripristinato, se presente
     * @sideEffects crea binding, configura Navigation/bottom bar e può gestire un deep link auth
     * @threadSafety chiamato dal framework sul main thread
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (intent.isAuthCallback()) {
            pendingLoadingMessage = getString(R.string.global_loading)
        }

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        applyPendingGlobalLoading()

        val navController = findNavController(R.id.nav_host_fragment_activity_main)
        appBarConfiguration = AppBarConfiguration(
            setOf(
                R.id.navigation_map,
                R.id.navigation_favorites,
            ),
        )
        setupActionBarWithNavController(navController, appBarConfiguration)
        supportActionBar?.hide()

        binding.navMapItem.setOnClickListener {
            if (navController.currentDestination?.id != R.id.navigation_map) {
                navController.navigateToTopLevelDestination(R.id.navigation_map)
            }
        }

        binding.navFavoritesItem.setOnClickListener {
            if (navController.currentDestination?.id != R.id.navigation_favorites) {
                navController.navigateToTopLevelDestination(R.id.navigation_favorites)
            }
        }

        navController.addOnDestinationChangedListener { _, destination, _ ->
            updateBottomNavigationSelection(destination.id)
            when (destination.id) {
                R.id.navigation_map,
                R.id.navigation_favorites -> showBottomNavigation()

                R.id.navigation_create_page,
                R.id.navigation_diary_detail,
                R.id.navigation_auth_gate,
                R.id.navigation_auth,
                R.id.navigation_register,
                R.id.navigation_complete_profile,
                R.id.navigation_camera_capture,
                R.id.navigation_page_detail -> hideMainNavigation()
            }
        }

        handleAuthDeeplink(intent)
    }

    /**
     * Gestisce intent ricevuti mentre l'Activity è già viva.
     *
     * Serve soprattutto per i callback OAuth: Android può consegnarli a un'istanza esistente
     * invece di crearne una nuova.
     *
     * @param intent intent ricevuto dall'Activity, incluso un eventuale deep link
     * @sideEffects aggiorna l'intent corrente e può completare il flusso di autenticazione
     * @threadSafety chiamato dal framework sul main thread
     */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleAuthDeeplink(intent)
    }

    /**
     * Avvia una sincronizzazione best-effort quando l'app torna visibile.
     *
     * Questo recupera modifiche remote o invia dati pendenti senza legare la sync a una singola
     * schermata.
     *
     * @sideEffects enqueue di un lavoro di sincronizzazione one-shot
     * @threadSafety chiamato dal framework sul main thread
     */
    override fun onStart() {
        super.onStart()
        (application as GeoPagesApplication).appModule.enqueueOneTimeSync()
    }

    /**
     * Delegazione standard del pulsante Up al Navigation Component.
     *
     * @return `true` se la navigazione Up è stata consumata
     * @sideEffects può cambiare destination corrente
     * @threadSafety chiamato dal framework sul main thread
     */
    override fun onSupportNavigateUp(): Boolean {
        val navHostFragment = supportFragmentManager
            .findFragmentById(R.id.nav_host_fragment_activity_main) as NavHostFragment
        val navController = navHostFragment.navController
        return navController.navigateUp(appBarConfiguration) || super.onSupportNavigateUp()
    }

    /**
     * Mostra il loader globale con un breve ritardo.
     *
     * Il delay evita lampeggiamenti quando una navigazione o una query terminano quasi subito.
     *
     * @param message messaggio mostrato durante il caricamento
     * @sideEffects pianifica o aggiorna l'overlay globale
     * @threadSafety chiamare sul main thread Android
     */
    override fun showGlobalLoading(message: String) {
        pendingLoadingMessage = message
        if (!::binding.isInitialized) return

        isGlobalLoadingHideScheduled = false
        binding.root.removeCallbacks(hideGlobalLoadingRunnable)

        if (binding.globalLoadingOverlay.visibility == View.VISIBLE) {
            binding.globalLoadingText.text = message
            return
        }

        // Il loader globale appare con un piccolo delay: evita flash visivi
        // quando una transizione o un caricamento dura pochissimo.
        if (!isGlobalLoadingShowScheduled) {
            isGlobalLoadingShowScheduled = true
            binding.root.postDelayed(
                showGlobalLoadingRunnable,
                GLOBAL_LOADING_APPEAR_DELAY_MILLIS,
            )
        }
    }

    /**
     * Mostra immediatamente il loader globale.
     *
     * Viene usato quando un flash UI sarebbe particolarmente evidente, per esempio durante il
     * ritorno dal browser nel flusso di autenticazione.
     *
     * @param message messaggio mostrato durante il caricamento
     * @sideEffects mostra subito l'overlay globale e annulla hide/show pendenti
     * @threadSafety chiamare sul main thread Android
     */
    override fun showGlobalLoadingImmediately(message: String) {
        pendingLoadingMessage = message
        if (!::binding.isInitialized) return

        isGlobalLoadingShowScheduled = false
        isGlobalLoadingHideScheduled = false
        binding.root.removeCallbacks(showGlobalLoadingRunnable)
        binding.root.removeCallbacks(hideGlobalLoadingRunnable)
        binding.globalLoadingText.text = message
        binding.globalLoadingOverlay.visibility = View.VISIBLE
        if (globalLoadingShownAtMillis == null) {
            globalLoadingShownAtMillis = SystemClock.elapsedRealtime()
        }
    }

    /**
     * Nasconde il loader globale rispettando una durata minima visibile.
     *
     * La durata minima rende le transizioni più stabili: un overlay che appare e sparisce in
     * pochi millisecondi viene percepito come sfarfallio.
     *
     * @sideEffects può nascondere subito l'overlay o pianificare la chiusura
     * @threadSafety chiamare sul main thread Android
     */
    override fun hideGlobalLoading() {
        pendingLoadingMessage = null
        if (!::binding.isInitialized) return

        isGlobalLoadingShowScheduled = false
        binding.root.removeCallbacks(showGlobalLoadingRunnable)

        val shownAt = globalLoadingShownAtMillis
        if (binding.globalLoadingOverlay.visibility != View.VISIBLE || shownAt == null) {
            hideGlobalLoadingNow()
            return
        }

        val elapsedMillis = SystemClock.elapsedRealtime() - shownAt
        if (elapsedMillis >= GLOBAL_LOADING_MIN_VISIBLE_MILLIS) {
            hideGlobalLoadingNow()
        } else if (!isGlobalLoadingHideScheduled) {
            // Se il loader è già comparso, resta visibile per un tempo minimo:
            // l'occhio percepisce meno scatti tra una schermata e l'altra.
            isGlobalLoadingHideScheduled = true
            binding.root.postDelayed(
                hideGlobalLoadingRunnable,
                GLOBAL_LOADING_MIN_VISIBLE_MILLIS - elapsedMillis,
            )
        }
    }

    /**
     * Indica se il loader globale è visibile o programmato.
     *
     * Consideriamo anche show/hide pendenti perché alcune schermate devono evitare di
     * programmare loader concorrenti durante transizioni ravvicinate.
     *
     * @return `true` quando il loader è visibile o sta per esserlo
     * @sideEffects nessuno
     * @threadSafety chiamare sul main thread Android
     */
    override fun isGlobalLoadingVisible(): Boolean {
        if (!::binding.isInitialized) {
            return pendingLoadingMessage != null || isGlobalLoadingShowScheduled
        }

        return pendingLoadingMessage != null ||
            isGlobalLoadingShowScheduled ||
            binding.globalLoadingOverlay.visibility == View.VISIBLE
    }

    /**
     * Esegue back navigation mostrando il loader globale durante la transizione.
     *
     * Alcune schermate pesanti, come mappa o dettagli con media, usano questo helper per
     * evitare vuoti visivi mentre il NavController ricompone la destination precedente.
     *
     * @param message messaggio mostrato durante la transizione
     * @sideEffects mostra loader, esegue `popBackStack` e programma la chiusura del loader
     * @threadSafety chiamare sul main thread Android
     */
    override fun popBackStackWithGlobalLoading(message: String) {
        if (!::binding.isInitialized) {
            findNavController(R.id.nav_host_fragment_activity_main).popBackStack()
            return
        }

        showGlobalLoading(message)
        findNavController(R.id.nav_host_fragment_activity_main).popBackStack()
        binding.root.post { hideGlobalLoading() }
    }

    /**
     * Applica un loader richiesto prima che il binding fosse disponibile.
     *
     * Questo caso avviene quando l'Activity viene avviata da un deep link auth e deve mostrare
     * feedback già durante la creazione della UI.
     *
     * @sideEffects aggiorna overlay globale e timestamp di visibilità
     * @threadSafety chiamare sul main thread Android dopo l'inflate del binding
     */
    private fun applyPendingGlobalLoading() {
        val message = pendingLoadingMessage
        if (message == null) {
            binding.globalLoadingOverlay.visibility = View.GONE
        } else {
            binding.globalLoadingText.text = message
            binding.globalLoadingOverlay.visibility = View.VISIBLE
            if (globalLoadingShownAtMillis == null) {
                globalLoadingShownAtMillis = SystemClock.elapsedRealtime()
            }
        }
    }

    /**
     * Nasconde immediatamente il loader globale e annulla hide pendenti.
     *
     * @sideEffects aggiorna overlay, callback e timestamp interni
     * @threadSafety chiamare sul main thread Android
     */
    private fun hideGlobalLoadingNow() {
        if (!::binding.isInitialized) return

        isGlobalLoadingHideScheduled = false
        binding.root.removeCallbacks(hideGlobalLoadingRunnable)
        globalLoadingShownAtMillis = null
        binding.globalLoadingOverlay.visibility = View.GONE
    }

    /**
     * Mostra la bottom navigation nelle destination principali.
     *
     * @sideEffects rende visibile la bottom bar custom
     * @threadSafety chiamare sul main thread Android
     */
    private fun showBottomNavigation() {
        binding.bottomBar.visibility = View.VISIBLE
    }

    /**
     * Nasconde la navigazione principale nelle schermate di dettaglio o flussi modali.
     *
     * @sideEffects nasconde la bottom bar custom
     * @threadSafety chiamare sul main thread Android
     */
    private fun hideMainNavigation() {
        binding.bottomBar.visibility = View.GONE
    }

    /**
     * Naviga verso una destination top-level preservando lo stato precedente.
     *
     * Usiamo `saveState`/`restoreState` perché Mappa e Preferiti sono tab principali: tornare
     * su una tab non dovrebbe ricrearla inutilmente o perdere scroll/stato interno.
     *
     * @param destinationId id Navigation della tab richiesta
     * @sideEffects cambia destination del `NavController`
     * @threadSafety chiamare sul main thread Android
     */
    private fun androidx.navigation.NavController.navigateToTopLevelDestination(destinationId: Int) {
        navigate(
            destinationId,
            null,
            navOptions {
                popUpTo(R.id.navigation_map) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            },
        )
    }

    /**
     * Aggiorna la selezione visuale della bottom navigation custom.
     *
     * @param destinationId id della destination corrente
     * @sideEffects aggiorna colori, background e tint delle tab
     * @threadSafety chiamare sul main thread Android
     */
    private fun updateBottomNavigationSelection(destinationId: Int) {
        updateBottomNavigationItem(
            item = binding.navMapItem,
            isSelected = destinationId == R.id.navigation_map,
        )
        updateBottomNavigationItem(
            item = binding.navFavoritesItem,
            isSelected = destinationId == R.id.navigation_favorites,
        )
    }

    /**
     * Applica lo stile selezionato/non selezionato a una voce della bottom navigation.
     *
     * La bottom bar è custom e non usa `BottomNavigationView`, quindi colore testo, sfondo e
     * tint delle icone vengono mantenuti esplicitamente qui.
     *
     * @param item view testuale/icona della tab
     * @param isSelected indica se la tab rappresenta la destination corrente
     * @sideEffects modifica colore, background e tint dei drawable della view
     * @threadSafety chiamare sul main thread Android
     */
    private fun updateBottomNavigationItem(item: android.widget.TextView, isSelected: Boolean) {
        val selectedColor = ContextCompat.getColor(this, R.color.md_primary)
        val unselectedColor = ContextCompat.getColor(this, R.color.md_on_surface_variant)
        val itemColor = if (isSelected) selectedColor else unselectedColor

        item.setTextColor(itemColor)
        item.background = ContextCompat.getDrawable(
            this,
            if (isSelected) R.drawable.bg_bottom_nav_selected else R.drawable.bg_bottom_nav_unselected,
        )
        item.compoundDrawables.filterNotNull().forEach { drawable ->
            drawable.mutate().setTintList(ColorStateList.valueOf(itemColor))
        }
    }

    /**
     * Completa il flusso di autenticazione quando l'app riceve il deep link OAuth.
     *
     * Il loader resta visibile mentre Supabase ricostruisce la sessione. Dopo il successo si
     * torna all'auth gate, che decide la destination finale in base allo stato profilo/sessione.
     *
     * @param intent intent potenzialmente contenente il callback auth
     * @sideEffects può mostrare loader, aggiornare sessione remota, navigare o mostrare errore
     * @threadSafety chiamare sul main thread Android; callback remoti rientrano con
     * `runOnUiThread`
     */
    private fun handleAuthDeeplink(intent: Intent) {
        if (!intent.isAuthCallback()) return

        // Durante il ritorno dal browser/OAuth mostriamo subito il loader
        // per non far riapparire Login/AuthGate mentre Supabase ricostruisce la sessione.
        showGlobalLoadingImmediately(getString(R.string.global_loading))

        val appModule = (application as GeoPagesApplication).appModule
        appModule.handleAuthDeeplink(
            intent = intent,
            onSessionSuccess = {
                runOnUiThread {
                    val navController = findNavController(R.id.nav_host_fragment_activity_main)
                    val authDestinationToRemove = when (navController.currentDestination?.id) {
                        R.id.navigation_auth,
                        R.id.navigation_register,
                        R.id.navigation_auth_gate -> navController.currentDestination?.id
                        else -> null
                    }

                    navController.navigate(
                        R.id.navigation_auth_gate,
                        null,
                        navOptions {
                            authDestinationToRemove?.let { destinationId ->
                                popUpTo(destinationId) {
                                    inclusive = true
                                }
                            }
                            launchSingleTop = true
                        },
                    )
                }
            },
            onError = { error ->
                runOnUiThread {
                    hideGlobalLoading()
                    Toast.makeText(
                        this,
                        error.message ?: "Errore durante il callback di autenticazione.",
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            },
        )
    }

    /**
     * Riconosce i deep link riservati al callback di autenticazione Supabase.
     *
     * @return `true` se scheme e host corrispondono al callback auth configurato
     * @sideEffects nessuno
     * @threadSafety stateless
     */
    private fun Intent.isAuthCallback(): Boolean =
        data?.scheme == SupabaseClientProvider.AUTH_DEEPLINK_SCHEME &&
            data?.host == SupabaseClientProvider.AUTH_DEEPLINK_HOST

    private companion object {
        /**
         * Ritardo prima di mostrare il loader globale per operazioni potenzialmente brevissime.
         */
        const val GLOBAL_LOADING_APPEAR_DELAY_MILLIS = 50L

        /**
         * Durata minima del loader una volta visibile per evitare sfarfallii percettibili.
         */
        const val GLOBAL_LOADING_MIN_VISIBLE_MILLIS = 200L
    }
}
