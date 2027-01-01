package com.example.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.util.Locale

class ChannelsRepository(
    private val radioApi: RadioBrowserService = RadioBrowserClient.service,
) {
    private val _radios = MutableStateFlow(
        TurkishChannelsCatalog.curatedRadios.sortedByDescending { it.popularityScore }
    )
    val radios: StateFlow<List<MediaChannel>> = _radios.asStateFlow()

    private val _tvs = MutableStateFlow(
        TurkishChannelsCatalog.curatedTvs.sortedByDescending { it.popularityScore }
    )
    val tvs: StateFlow<List<MediaChannel>> = _tvs.asStateFlow()

    private val _isRefreshingRadios = MutableStateFlow(false)
    val isRefreshingRadios: StateFlow<Boolean> = _isRefreshingRadios.asStateFlow()

    private val _lastSyncStatus = MutableStateFlow<String?>(null)
    val lastSyncStatus: StateFlow<String?> = _lastSyncStatus.asStateFlow()

    /**
     * Fetches live Turkish radio popularity rankings from Radio Browser API
     * and enriches/merges with the curated catalog without losing verified streams.
     */
    suspend fun refreshRadiosByPopularity() = withContext(Dispatchers.IO) {
        if (_isRefreshingRadios.value) return@withContext
        _isRefreshingRadios.value = true
        try {
            val remote = radioApi.getTopTurkishRadios()
                .filter { it.lastCheckOk == 1 && (it.urlResolved.isNotBlank() || it.url.isNotBlank()) }
                .filter { it.name.isNotBlank() && it.name.length <= 45 }

            if (remote.isNotEmpty()) {
                val curated = TurkishChannelsCatalog.curatedRadios
                val mergedByKey = LinkedHashMap<String, MediaChannel>()

                // Keep curated items first and boost popularity if matched remotely
                val remoteIndex = remote.associateBy { normalizeName(it.name) }
                val palette = listOf(0xFF00D4FF, 0xFFFF3B4E, 0xFFFFB020, 0xFF10D98E, 0xFF7E57C2, 0xFFFF7A1A)

                curated.forEach { item ->
                    val norm = normalizeName(item.name)
                    val matched = remoteIndex[norm] ?: remote.firstOrNull {
                        normalizeName(it.name).contains(norm.take(6)) && norm.length >= 6
                    }
                    val updatedScore = if (matched != null) {
                        maxOf(item.popularityScore, 5000 + matched.clickCount.coerceAtMost(20000))
                    } else {
                        item.popularityScore
                    }
                    val updatedLogo = matched?.favicon?.takeIf { it.startsWith("https://") } ?: item.logoUrl
                    mergedByKey[norm] = item.copy(
                        popularityScore = updatedScore,
                        logoUrl = updatedLogo,
                    )
                }

                // Append popular live stations discovered via Radio Browser
                var idx = 0
                remote.take(25).forEach { dto ->
                    val cleanName = dto.name.trim()
                    val norm = normalizeName(cleanName)
                    if (!mergedByKey.containsKey(norm) && mergedByKey.size < 36) {
                        val stream = dto.urlResolved.ifBlank { dto.url }.trim()
                        if (stream.startsWith("http")) {
                            val inferredCat = inferCategory(dto.tags, cleanName)
                            mergedByKey[norm] = MediaChannel(
                                id = "rb_${dto.stationUuid.ifBlank { norm }}",
                                name = cleanName,
                                subtitle = buildString {
                                    append(inferredCat)
                                    if (dto.bitrate > 0) append(" • ${dto.bitrate} kbps")
                                },
                                type = ChannelType.RADIO,
                                category = inferredCat,
                                popularityScore = dto.clickCount.coerceAtLeast(100),
                                streamUrl = stream,
                                fallbackWebUrl = dto.homepage.takeIf { it.startsWith("http") } ?: stream,
                                badgeText = if (dto.bitrate > 0) "${dto.bitrate}k" else "TR",
                                accentHex = palette[idx % palette.size],
                                logoUrl = dto.favicon.takeIf { it.startsWith("https://") },
                            )
                            idx++
                        }
                    }
                }

                _radios.value = mergedByKey.values.sortedByDescending { it.popularityScore }
                _lastSyncStatus.value = "Canlı popülerlik güncellendi (${_radios.value.size} radyo)"
            }
        } catch (_: Exception) {
            _lastSyncStatus.value = "Türkiye popüler radyo listesi hazır"
        } finally {
            _isRefreshingRadios.value = false
        }
    }

    fun findChannelById(id: String): MediaChannel? {
        return _radios.value.firstOrNull { it.id == id }
            ?: _tvs.value.firstOrNull { it.id == id }
    }

    private fun normalizeName(raw: String): String {
        val tr = Locale.forLanguageTag("tr-TR")
        val stripped = raw.lowercase(tr)
            .replace("radyo", "")
            .replace("fm", "")
            .replace("türkiye", "")
            .replace("turkiye", "")
            .replace(Regex("[^a-z0-9çğıöşü]"), "")
        return stripped.ifBlank {
            raw.lowercase(tr).replace(Regex("[^a-z0-9çğıöşü]"), "")
        }
    }

    private fun inferCategory(tags: String, name: String): String {
        val hay = "$tags $name".lowercase(Locale.forLanguageTag("tr-TR"))
        return when {
            hay.contains("news") || hay.contains("haber") -> "Haber"
            hay.contains("arabesk") || hay.contains("damar") || hay.contains("fantezi") -> "Arabesk"
            hay.contains("slow") || hay.contains("love") || hay.contains("aşk") -> "Slow"
            hay.contains("rock") || hay.contains("metal") || hay.contains("alternatif") -> "Rock"
            hay.contains("english") || hay.contains("foreign") || hay.contains("dance") || hay.contains("top40") -> "Yabancı"
            else -> "Pop"
        }
    }
}
