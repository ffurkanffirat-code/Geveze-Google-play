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
import com.example.YolMedyaApp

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

    override fun onCreateSession(sessionInfo: SessionInfo): Session {
        return GevezeCarSession()
    }
}

class GevezeCarSession : Session() {
    private var mapRenderer: GevezeCarMapRenderer? = null

    override fun onCreateScreen(intent: Intent): Screen {
        val renderer = GevezeCarMapRenderer(carContext, lifecycle).also {
            mapRenderer = it
        }
        val app = carContext.applicationContext as YolMedyaApp
        app.container.locationTracker.startTracking()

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

        return GevezeNavigationScreen(
            carContext = carContext,
            mapRenderer = renderer,
            onStopNav = { app.container.navigationRepository.stopNavigation() },
        )
    }

    override fun onCarConfigurationChanged(newConfiguration: Configuration) {
        mapRenderer?.onDarkModeChanged()
    }
}
