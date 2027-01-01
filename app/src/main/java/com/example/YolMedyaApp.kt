package com.example

import android.app.Application
import android.content.Context
import com.example.data.ActivePlayback
import com.example.data.AiCopilotRepository
import com.example.data.BreakReminderManager
import com.example.data.ChannelsRepository
import com.example.data.LocationTracker
import com.example.data.NavigationRepository
import com.example.data.PreferencesRepository
import com.example.data.WeatherRepository
import com.example.obd.ObdManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import org.osmdroid.config.Configuration
import java.io.File

class AppContainer(application: Application) {
    val preferencesRepository = PreferencesRepository(application)
    val channelsRepository = ChannelsRepository()
    val locationTracker = LocationTracker(application)
    val weatherRepository = WeatherRepository()
    val breakReminderManager = BreakReminderManager(application)
    val aiCopilotRepository = AiCopilotRepository()
    val navigationRepository = NavigationRepository()
    val obdManager = ObdManager(application)
    val activePlayback = MutableStateFlow(ActivePlayback())
}

class YolMedyaApp : Application() {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        initOsmdroid()
        container = AppContainer(this)
        appScope.launch {
            runCatching { container.channelsRepository.refreshRadiosByPopularity() }
        }
    }

    private fun initOsmdroid() {
        runCatching {
            val prefs = getSharedPreferences("osmdroid_prefs", Context.MODE_PRIVATE)
            val baseDir = File(filesDir, "osmdroid").apply { mkdirs() }
            val tileCacheDir = File(cacheDir, "osmdroid_tiles").apply { mkdirs() }

            Configuration.getInstance().apply {
                load(this@YolMedyaApp, prefs)
                userAgentValue = "Geveze/8.0 ($packageName)"
                osmdroidBasePath = baseDir
                osmdroidTileCache = tileCacheDir
                tileFileSystemCacheMaxBytes = 320L * 1024L * 1024L
                tileFileSystemCacheTrimBytes = 240L * 1024L * 1024L
                tileDownloadThreads = 8
                tileFileSystemThreads = 6
                expirationExtendedDuration = 1000L * 60L * 60L * 24L * 14L
                isDebugMapView = false
            }
        }
    }
}
