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
                R.id.navigation_favorites
            )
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

                R.id.navigation_create_diary,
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

        binding.mainFab.setOnClickListener {
            when (navController.currentDestination?.id) {
                R.id.navigation_map,
                R.id.navigation_favorites -> navController.navigate(R.id.navigation_create_diary)
            }
        }

        handleAuthDeeplink(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleAuthDeeplink(intent)
    }

    override fun onStart() {
        super.onStart()
        (application as GeoPagesApplication).appModule.enqueueOneTimeSync()
    }

    override fun onSupportNavigateUp(): Boolean {
        val navHostFragment = supportFragmentManager
            .findFragmentById(R.id.nav_host_fragment_activity_main) as NavHostFragment
        val navController = navHostFragment.navController
        return navController.navigateUp(appBarConfiguration) || super.onSupportNavigateUp()
    }

    override fun showGlobalLoading(message: String) {
        pendingLoadingMessage = message
        if (!::binding.isInitialized) return

        isGlobalLoadingHideScheduled = false
        binding.root.removeCallbacks(hideGlobalLoadingRunnable)

        if (binding.globalLoadingOverlay.visibility == View.VISIBLE) {
            binding.globalLoadingText.text = message
            return
        }

        if (!isGlobalLoadingShowScheduled) {
            isGlobalLoadingShowScheduled = true
            binding.root.postDelayed(
                showGlobalLoadingRunnable,
                GLOBAL_LOADING_APPEAR_DELAY_MILLIS,
            )
        }
    }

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
            isGlobalLoadingHideScheduled = true
            binding.root.postDelayed(
                hideGlobalLoadingRunnable,
                GLOBAL_LOADING_MIN_VISIBLE_MILLIS - elapsedMillis,
            )
        }
    }

    override fun isGlobalLoadingVisible(): Boolean {
        if (!::binding.isInitialized) {
            return pendingLoadingMessage != null || isGlobalLoadingShowScheduled
        }

        return pendingLoadingMessage != null ||
            isGlobalLoadingShowScheduled ||
            binding.globalLoadingOverlay.visibility == View.VISIBLE
    }

    override fun popBackStackWithGlobalLoading(message: String) {
        if (!::binding.isInitialized) {
            findNavController(R.id.nav_host_fragment_activity_main).popBackStack()
            return
        }

        showGlobalLoading(message)
        findNavController(R.id.nav_host_fragment_activity_main).popBackStack()
        binding.root.post { hideGlobalLoading() }
    }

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

    private fun hideGlobalLoadingNow() {
        if (!::binding.isInitialized) return

        isGlobalLoadingHideScheduled = false
        binding.root.removeCallbacks(hideGlobalLoadingRunnable)
        globalLoadingShownAtMillis = null
        binding.globalLoadingOverlay.visibility = View.GONE
    }

    private fun showMainNavigation(iconResId: Int, contentDescription: String) {
        binding.bottomBar.visibility = View.VISIBLE
        binding.mainFab.visibility = View.VISIBLE
        binding.mainFab.isClickable = true
        binding.mainFab.setImageResource(iconResId)
        binding.mainFab.contentDescription = contentDescription
    }

    private fun showBottomNavigation() {
        binding.bottomBar.visibility = View.VISIBLE
        binding.mainFab.visibility = View.GONE
        binding.mainFab.isClickable = false
    }

    private fun hideMainNavigation() {
        binding.bottomBar.visibility = View.GONE
        binding.mainFab.visibility = View.GONE
        binding.mainFab.isClickable = false
    }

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

    private fun handleAuthDeeplink(intent: Intent) {
        if (!intent.isAuthCallback()) return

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

    private fun Intent.isAuthCallback(): Boolean =
        data?.scheme == SupabaseClientProvider.AUTH_DEEPLINK_SCHEME &&
            data?.host == SupabaseClientProvider.AUTH_DEEPLINK_HOST

    private companion object {
        const val GLOBAL_LOADING_APPEAR_DELAY_MILLIS = 50L
        const val GLOBAL_LOADING_MIN_VISIBLE_MILLIS = 200L
    }
}
