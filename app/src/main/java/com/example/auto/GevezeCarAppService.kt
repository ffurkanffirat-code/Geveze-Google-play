package com.example.auto

import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.res.Configuration
import androidx.car.app.CarAppService
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.car.app.SessionInfo
import androidx.car.app.navigation.NavigationManager
import androidx.car.app.navigation.NavigationManagerCallback
import androidx.car.app.validation.HostValidator
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.example.YolMedyaApp
import com.example.data.LocationTracker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Official Android Auto CarAppService exposing Geveze's live Satellite/Street navigation map,
 * turn-by-turn routing, destination search, and live Turkish radio picker on car displays.
 */
class GevezeCarAppService : CarAppService() {

    override fun createHostValidator(): HostValidator {
        return if ((applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0) {
            HostValidator.ALLOW_ALL_HOSTS_VALIDATOR
        } else {
            HostValidator.Builder(applicationContext)
                .addAllowedHosts(androidx.car.app.R.array.hosts_allowlist_sample)
                .build()
        }
    }

    override fun onCreateSession(): Session = GevezeCarSession()

    override fun onCreateSession(sessionInfo: SessionInfo): Session = GevezeCarSession()
}

class GevezeCarSession : Session() {
    private var mapRenderer: GevezeCarMapRenderer? = null
    private var navigationScreen: GevezeNavigationScreen? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var navigationActive = false

    override fun onCreateScreen(intent: Intent): Screen {
        val app = carContext.applicationContext as YolMedyaApp
        app.container.locationTracker.startTracking(LocationTracker.HOLDER_AUTO)
        GevezeDriveService.start(carContext)

        val renderer = GevezeCarMapRenderer(carContext, lifecycle).also {
            mapRenderer = it
        }

        val navManager = carContext.getCarService(NavigationManager::class.java)
        navManager.setNavigationManagerCallback(
            object : NavigationManagerCallback {
                override fun onStopNavigation() {
                    app.container.navigationRepository.stopNavigation()
                }

                override fun onAutoDriveEnabled() {
                    // Required hook for Google Play navigation review verification
                }
            },
        )

        scope.launch {
            app.container.navigationRepository.state.collectLatest { nav ->
                runCatching {
                    if (nav.activeRoute != null || nav.isRouting) {
                        if (!navigationActive) {
                            navManager.navigationStarted()
                            navigationActive = true
                        }
                        navManager.updateTrip(GevezeAutoSupport.buildTrip(nav))
                    } else if (navigationActive) {
                        navManager.navigationEnded()
                        navigationActive = false
                    }
                }
            }
        }

        lifecycle.addObserver(
            object : DefaultLifecycleObserver {
                override fun onDestroy(owner: LifecycleOwner) {
                    runCatching {
                        if (navigationActive) {
                            navManager.navigationEnded()
                            navigationActive = false
                        }
                    }
                    app.container.locationTracker.stopTracking(LocationTracker.HOLDER_AUTO)
                    if (app.container.navigationRepository.state.value.activeRoute == null) {
                        GevezeDriveService.stop(carContext)
                    }
                    scope.cancel()
                }
            },
        )

        return GevezeNavigationScreen(
            carContext = carContext,
            mapRenderer = renderer,
            onStopNav = { app.container.navigationRepository.stopNavigation() },
            initialNavigateIntent = intent,
        ).also { navigationScreen = it }
    }

    override fun onNewIntent(intent: Intent) {
        navigationScreen?.handleNavigateIntent(intent)
    }

    override fun onCarConfigurationChanged(newConfiguration: Configuration) {
        mapRenderer?.onDarkModeChanged()
    }
}
