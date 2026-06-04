package it.unipi.a.rossini6.geopages

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.navigation.findNavController
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.AppBarConfiguration
import androidx.navigation.ui.navigateUp
import androidx.navigation.ui.setupActionBarWithNavController
import it.unipi.a.rossini6.geopages.databinding.ActivityMainBinding
import it.unipi.a.rossini6.geopages.ui.createpage.CreatePageFragment

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var appBarConfiguration: AppBarConfiguration

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val navController = findNavController(R.id.nav_host_fragment_activity_main)
        appBarConfiguration = AppBarConfiguration(
            setOf(
                R.id.navigation_map,
                R.id.navigation_favorites
            )
        )
        setupActionBarWithNavController(navController, appBarConfiguration)

        binding.navMapItem.setOnClickListener {
            if (navController.currentDestination?.id != R.id.navigation_map) {
                navController.navigate(R.id.navigation_map)
            }
        }

        binding.navFavoritesItem.setOnClickListener {
            if (navController.currentDestination?.id != R.id.navigation_favorites) {
                navController.navigate(R.id.navigation_favorites)
            }
        }

        navController.addOnDestinationChangedListener { _, destination, _ ->
            updateBottomNavigationSelection(destination.id)
            when (destination.id) {
                R.id.navigation_map,
                R.id.navigation_favorites -> showMainNavigation(
                    iconResId = R.drawable.ic_add_location_24,
                    contentDescription = getString(R.string.fab_create_diary)
                )

                R.id.navigation_diary_detail -> showMainNavigation(
                    iconResId = R.drawable.ic_note_add_24,
                    contentDescription = getString(R.string.fab_create_page)
                )

                R.id.navigation_create_diary,
                R.id.navigation_create_page,
                R.id.navigation_auth,
                R.id.navigation_page_detail -> hideMainNavigation()
            }
        }

        binding.mainFab.setOnClickListener {
            when (navController.currentDestination?.id) {
                R.id.navigation_map,
                R.id.navigation_favorites -> navController.navigate(R.id.navigation_create_diary)

                R.id.navigation_diary_detail -> {
                    val diaryId = navController.currentBackStackEntry
                        ?.arguments
                        ?.getString(CreatePageFragment.ARG_DIARY_ID)
                    navController.navigate(
                        R.id.navigation_create_page,
                        Bundle().apply { putString(CreatePageFragment.ARG_DIARY_ID, diaryId) },
                    )
                }
            }
        }

        handleAuthDeeplink(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleAuthDeeplink(intent)
    }

    override fun onSupportNavigateUp(): Boolean {
        val navHostFragment = supportFragmentManager
            .findFragmentById(R.id.nav_host_fragment_activity_main) as NavHostFragment
        val navController = navHostFragment.navController
        return navController.navigateUp(appBarConfiguration) || super.onSupportNavigateUp()
    }

    private fun showMainNavigation(iconResId: Int, contentDescription: String) {
        binding.bottomBar.visibility = View.VISIBLE
        binding.mainFab.visibility = View.VISIBLE
        binding.mainFab.isClickable = true
        binding.mainFab.setImageResource(iconResId)
        binding.mainFab.contentDescription = contentDescription
    }

    private fun hideMainNavigation() {
        binding.bottomBar.visibility = View.GONE
        binding.mainFab.visibility = View.GONE
        binding.mainFab.isClickable = false
    }

    private fun updateBottomNavigationSelection(destinationId: Int) {
        val selectedColor = ContextCompat.getColor(this, R.color.purple_500)
        val unselectedColor = ContextCompat.getColor(this, R.color.black)

        binding.navMapItem.setTextColor(
            if (destinationId == R.id.navigation_map) selectedColor else unselectedColor
        )
        binding.navMapItem.compoundDrawables.filterNotNull().forEach { drawable ->
            drawable.setTint(if (destinationId == R.id.navigation_map) selectedColor else unselectedColor)
        }

        binding.navFavoritesItem.setTextColor(
            if (destinationId == R.id.navigation_favorites) selectedColor else unselectedColor
        )
        binding.navFavoritesItem.compoundDrawables.filterNotNull().forEach { drawable ->
            drawable.setTint(if (destinationId == R.id.navigation_favorites) selectedColor else unselectedColor)
        }
    }

    private fun handleAuthDeeplink(intent: Intent) {
        val appModule = (application as GeoPagesApplication).appModule
        appModule.handleAuthDeeplink(
            intent = intent,
            onSessionSuccess = {
                findNavController(R.id.nav_host_fragment_activity_main).navigate(R.id.navigation_map)
            },
            onError = { error ->
                Toast.makeText(
                    this,
                    error.message ?: "Errore durante il callback di autenticazione.",
                    Toast.LENGTH_SHORT,
                ).show()
            },
        )
    }
}
