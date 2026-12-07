package com.example.waygofrontend

import android.content.res.Configuration
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import androidx.activity.enableEdgeToEdge
import androidx.activity.addCallback
import androidx.annotation.IdRes
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavController
import androidx.navigation.NavOptions
import androidx.navigation.fragment.NavHostFragment
import com.example.waygofrontend.databinding.ActivityMainBinding
import com.example.waygofrontend.di.AppContainer
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var navController: NavController

    private var hasTrips = false
    private var selectedDestinationId: String? = null
    private var selectedTripId: String? = "trip_01"
    private val lockBadges = mutableListOf<View>()

    override fun onCreate(savedInstanceState: Bundle?) {
        val isDark = getSharedPreferences(PREFS_THEME, MODE_PRIVATE).getBoolean(KEY_DARK_MODE, false)
        val desiredMode = if (isDark) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO
        if (AppCompatDelegate.getDefaultNightMode() != desiredMode) {
            AppCompatDelegate.setDefaultNightMode(desiredMode)
        }
        super.onCreate(savedInstanceState)
        AppContainer.init(this)
        hasTrips = savedInstanceState?.getBoolean(KEY_HAS_TRIPS) ?: false
        selectedDestinationId = savedInstanceState?.getString(KEY_SELECTED_DESTINATION)
        selectedTripId = savedInstanceState?.getString(KEY_SELECTED_TRIP) ?: "trip_01"

        enableEdgeToEdge()
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        val navHost = supportFragmentManager
            .findFragmentById(R.id.nav_host_fragment) as NavHostFragment
        navController = navHost.navController

        binding.bottomNav.setOnItemSelectedListener { item ->
            val needsTrip = item.itemId == R.id.tripsFragment ||
                item.itemId == R.id.bookingListFragment

            if (!hasTrips && needsTrip) {
                navController.navigate(R.id.tripPlannerFragment)
                true
            } else {
                navigateTopLevel(item.itemId)
                true
            }
        }

        navController.addOnDestinationChangedListener { _, destination, _ ->
            val isTopLevel = destination.id in topLevelDestinations
            binding.bottomNav.visibility = if (isTopLevel) View.VISIBLE else View.GONE
            if (isTopLevel) {
                binding.bottomNav.menu.findItem(destination.id)?.isChecked = true
            }
        }

        setupLockBadges()
        val isLoggedIn = AppContainer.getRepository().isLoggedIn()
        val isAdmin = AppContainer.getSessionManager().isAdmin()
        if (!isLoggedIn) {
            if (savedInstanceState == null) {
                val options = NavOptions.Builder()
                    .setPopUpTo(navController.graph.id, true, false)
                    .setRestoreState(false)
                    .build()
                navController.navigate(R.id.authFragment, null, options)
            }
        } else if (isAdmin) {
            if (savedInstanceState == null) {
                val options = NavOptions.Builder()
                    .setPopUpTo(navController.graph.id, true, false)
                    .setRestoreState(false)
                    .build()
                navController.navigate(R.id.adminFragment, null, options)
            }
        } else {
            syncInitialData()
        }

        onBackPressedDispatcher.addCallback(this) {
            if (navController.navigateUp()) {
                return@addCallback
            }
            val currentId = navController.currentDestination?.id
            if (currentId != null && currentId in topLevelDestinations && currentId != R.id.exploreFragment) {
                navigateTopLevel(R.id.exploreFragment)
            } else {
                finish()
            }
        }
    }

    private fun navigateTopLevel(@IdRes destinationId: Int, forceReset: Boolean = false) {
        if (!forceReset && navController.currentDestination?.id == destinationId) {
            return
        }
        val options = NavOptions.Builder()
            .setPopUpTo(navController.graph.id, true, false)
            .setRestoreState(false)
            .setLaunchSingleTop(!forceReset)
            .build()
        navController.navigate(destinationId, null, options)
    }

    fun onAuthSuccess() {
        hasTrips = false
        selectedDestinationId = null
        selectedTripId = null
        updateLockBadges()
        if (AppContainer.getSessionManager().isAdmin()) {
            val options = NavOptions.Builder()
                .setPopUpTo(navController.graph.id, true, false)
                .setRestoreState(false)
                .setLaunchSingleTop(true)
                .build()
            navController.navigate(R.id.adminFragment, null, options)
            return
        }
        syncInitialData()
        navigateTopLevel(R.id.exploreFragment, forceReset = true)
        binding.bottomNav.menu.findItem(R.id.exploreFragment)?.isChecked = true
    }

    fun onLoggedOut() {
        hasTrips = false
        selectedDestinationId = null
        selectedTripId = null
        updateLockBadges()
        val options = NavOptions.Builder()
            .setPopUpTo(navController.graph.id, true, false)
            .setRestoreState(false)
            .setLaunchSingleTop(true)
            .build()
        navController.navigate(R.id.authFragment, null, options)
    }

    private fun syncInitialData() {
        lifecycleScope.launch {
            val repo = AppContainer.getRepository()
            val userId = repo.currentUserId()
            repo.refreshDestinations()
            val tripsResponse = repo.refreshTrips(userId)
            val trips = if (tripsResponse.success) {
                tripsResponse.data.orEmpty()
            } else {
                repo.getTripsByUser(userId).first()
            }
            if (trips.isNotEmpty()) {
                hasTrips = true
                val activeTrip = trips.firstOrNull { it.id == selectedTripId } ?: trips.first()
                selectedTripId = activeTrip.id
                selectedDestinationId = activeTrip.destinationId
            } else {
                hasTrips = false
                selectedDestinationId = null
                selectedTripId = null
            }
            updateLockBadges()
        }
    }

    fun refreshUserTripsState() {
        syncInitialData()
    }

    fun openBookingForTrip(destinationId: String, tripId: String) {
        hasTrips = true
        selectedDestinationId = destinationId
        selectedTripId = tripId
        updateLockBadges()
        navigateTopLevel(R.id.bookingListFragment, forceReset = true)
        binding.bottomNav.menu.findItem(R.id.bookingListFragment)?.isChecked = true
    }

    fun onTripCreated(destinationId: String, tripId: String? = null) {
        hasTrips = true
        selectedDestinationId = destinationId
        if (tripId != null) {
            selectedTripId = tripId
        }
        updateLockBadges()
        navigateTopLevel(R.id.tripsFragment, forceReset = true)
        binding.bottomNav.menu.findItem(R.id.tripsFragment)?.isChecked = true
    }

    fun onTripAdded(destinationId: String, tripId: String? = null) {
        hasTrips = true
        selectedDestinationId = destinationId
        if (tripId != null) {
            selectedTripId = tripId
        }
        updateLockBadges()
    }

    fun setSelectedTrip(destinationId: String?, tripId: String?) {
        if (destinationId != null) selectedDestinationId = destinationId
        if (tripId != null) selectedTripId = tripId
    }

    fun selectedDestinationId(): String? = selectedDestinationId

    fun selectedTripId(): String? = selectedTripId

    private fun setupLockBadges() {
        val size = resources.getDimensionPixelSize(R.dimen.lock_badge_size)
        val padding = resources.getDimensionPixelSize(R.dimen.lock_badge_padding)
        val offset = resources.getDimensionPixelSize(R.dimen.lock_badge_offset)
        val offsetY = resources.getDimensionPixelSize(R.dimen.lock_badge_offset_y)
        listOf(R.id.tripsFragment, R.id.bookingListFragment).forEach { id ->
            val itemView = binding.bottomNav.findViewById<ViewGroup>(id) ?: return@forEach
            val badge = ImageView(this).apply {
                setImageResource(R.drawable.ic_lock)
                setColorFilter(ContextCompat.getColor(this@MainActivity, R.color.waygo_text_muted))
                setBackgroundResource(R.drawable.bg_lock_badge)
                setPadding(padding, padding, padding, padding)
                contentDescription = getString(R.string.cd_locked)
                translationX = offset.toFloat()
                translationY = offsetY.toFloat()
            }
            val params = FrameLayout.LayoutParams(size, size, Gravity.TOP or Gravity.CENTER_HORIZONTAL)
            itemView.addView(badge, params)
            lockBadges.add(badge)
        }
        updateLockBadges()
    }

    private fun updateLockBadges() {
        val visibility = if (hasTrips) View.GONE else View.VISIBLE
        lockBadges.forEach { it.visibility = visibility }
    }

    fun toggleTheme() {
        val nextDark = !isNightMode()
        getSharedPreferences(PREFS_THEME, MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_DARK_MODE, nextDark)
            .apply()
        AppCompatDelegate.setDefaultNightMode(
            if (nextDark) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO
        )
    }

    fun isNightMode(): Boolean {
        val mode = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        return mode == Configuration.UI_MODE_NIGHT_YES
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean(KEY_HAS_TRIPS, hasTrips)
        outState.putString(KEY_SELECTED_DESTINATION, selectedDestinationId)
        outState.putString(KEY_SELECTED_TRIP, selectedTripId)
        super.onSaveInstanceState(outState)
    }

    private companion object {
        const val PREFS_THEME = "waygo_theme"
        const val KEY_DARK_MODE = "dark_mode"
        const val KEY_HAS_TRIPS = "has_trips"
        const val KEY_SELECTED_DESTINATION = "selected_destination"
        const val KEY_SELECTED_TRIP = "selected_trip"

        val topLevelDestinations = setOf(
            R.id.exploreFragment,
            R.id.tripsFragment,
            R.id.bookingListFragment,
            R.id.profileFragment
        )
    }
}
