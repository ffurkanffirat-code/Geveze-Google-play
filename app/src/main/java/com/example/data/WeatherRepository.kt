package com.example.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import kotlin.math.abs

class WeatherRepository(
    private val service: OpenMeteoService = WeatherApiClient.service,
) {
    private val _weather = MutableStateFlow(WeatherSnapshot())
    val weather: StateFlow<WeatherSnapshot> = _weather.asStateFlow()

    private var lastFetchLat: Double? = null
    private var lastFetchLon: Double? = null
    private var lastFetchTime: Long = 0L

    // Default coordinate (Istanbul) when no GPS fix has arrived yet
    private val defaultLat = 41.0082
    private val defaultLon = 28.9784

    suspend fun refreshIfNeeded(
        latitude: Double?,
        longitude: Double?,
        hasGpsFix: Boolean,
        force: Boolean = false,
    ) = withContext(Dispatchers.IO) {
        val targetLat = if (hasGpsFix && latitude != null) latitude else defaultLat
        val targetLon = if (hasGpsFix && longitude != null) longitude else defaultLon
        val now = System.currentTimeMillis()
        val movedEnough = lastFetchLat == null ||
            lastFetchLon == null ||
            abs(targetLat - lastFetchLat!!) > 0.04 ||
            abs(targetLon - lastFetchLon!!) > 0.04
        val stale = (now - lastFetchTime) > 10 * 60 * 1000L

        if (!force && !stale && !movedEnough && _weather.value.temperatureC != null) {
            return@withContext
        }

        _weather.update { it.copy(isLoading = true, errorMessage = null) }
        try {
            val response = service.getCurrentWeather(targetLat, targetLon)
            val current = response.current
            if (current != null) {
                lastFetchLat = targetLat
                lastFetchLon = targetLon
                lastFetchTime = now
                _weather.value = WeatherSnapshot(
                    temperatureC = current.temperature2m,
                    weatherCode = current.weatherCode,
                    isDay = current.isDay == 1,
                    windKmh = current.windSpeed10m,
                    humidityPercent = current.humidity,
                    conditionLabel = WeatherApiClient.wmoCodeToTurkish(current.weatherCode),
                    isFromGps = hasGpsFix,
                    isLoading = false,
                    errorMessage = null,
                    updatedAtMillis = now,
                )
            } else {
                _weather.update { it.copy(isLoading = false, errorMessage = "Hava verisi alınamadı") }
            }
        } catch (_: Exception) {
            _weather.update {
                it.copy(
                    isLoading = false,
                    errorMessage = if (it.temperatureC == null) "Bağlantı yok" else null,
                )
            }
        }
    }
}
