package com.example.voice

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.Locale

enum class VoicePhase {
    IDLE,
    WAKE_LISTENING,
    COMMAND_LISTENING,
    PROCESSING,
    SPEAKING,
    ERROR,
}

data class VoiceAssistantState(
    val wakeModeEnabled: Boolean = false,
    val phase: VoicePhase = VoicePhase.IDLE,
    val liveTranscript: String = "",
    val lastReply: String = "",
    val soundLevel: Float = 0f,
    val errorMessage: String? = null,
    val speechAvailable: Boolean = true,
) {
    val isOverlayVisible: Boolean
        get() = phase == VoicePhase.COMMAND_LISTENING ||
            phase == VoicePhase.PROCESSING ||
            phase == VoicePhase.SPEAKING ||
            (phase == VoicePhase.ERROR && errorMessage != null)
}

sealed interface GevezeIntent {
    data class NavigateTo(val query: String) : GevezeIntent
    data object StopNavigation : GevezeIntent
    data class PlayRadio(val query: String?) : GevezeIntent
    data class PlayTv(val query: String?) : GevezeIntent
    data object OpenYouTubeMusic : GevezeIntent
    data object OpenYouTube : GevezeIntent
    data object OpenDashboard : GevezeIntent
    data object OpenObd : GevezeIntent
    data object TogglePlayPause : GevezeIntent
    data object NextChannel : GevezeIntent
    data object PreviousChannel : GevezeIntent
    data class SetFullscreen(val enabled: Boolean) : GevezeIntent
    data object ReadWeather : GevezeIntent
    data object MarkBreakTaken : GevezeIntent
    data object OpenThemes : GevezeIntent
    data object NextTheme : GevezeIntent
    data object MuteVoice : GevezeIntent
    data class AskAi(val prompt: String) : GevezeIntent
}

object GevezeCommandParser {
    private val tr = Locale.forLanguageTag("tr-TR")

    private val wakePrefixes = listOf(
        "hey geveze",
        "ey geveze",
        "merhaba geveze",
        "selam geveze",
        "alo geveze",
        "tamam geveze",
        "dinle geveze",
        "geveze",
    )

    /**
     * Checks whether the spoken Turkish utterance contains the "Hey Geveze" wake phrase.
     * Returns null if not triggered, or the trailing command text (possibly empty if user only said the wake word).
     */
    fun extractCommandAfterWakeWord(raw: String): String? {
        val norm = normalize(raw)
        for (prefix in wakePrefixes) {
            val idx = norm.indexOf(prefix)
            if (idx >= 0) {
                val after = norm.substring(idx + prefix.length).trim(' ', ',', '.', '!', '?')
                return after
            }
        }
        return null
    }

    fun parseCommand(raw: String): GevezeIntent {
        val trimmed = raw.trim()
        val norm = normalize(trimmed)

        // Stop navigation
        if (norm.contains("rotayı kapat") || norm.contains("rotayi kapat") ||
            norm.contains("navigasyonu kapat") || norm.contains("rotayı iptal") ||
            norm.contains("rotayi iptal") || norm.contains("yol tarifini kapat")
        ) {
            return GevezeIntent.StopNavigation
        }

        // Fullscreen controls
        if (norm.contains("tam ekrandan çık") || norm.contains("tam ekrandan cik") || norm.contains("küçült") || norm.contains("kucult")) {
            return GevezeIntent.SetFullscreen(false)
        }
        if (norm.contains("tam ekran")) {
            return GevezeIntent.SetFullscreen(true)
        }

        // Navigation intents ("ankara'ya git", "istanbul rota", "beni taksime götür", "en yakın benzinlik")
        val navTarget = extractNavigationTarget(norm)
        if (navTarget != null) {
            return GevezeIntent.NavigateTo(navTarget)
        }

        // YouTube Music / generic Music ("müzik aç", "şarkı aç", "youtube music")
        if (norm.contains("youtube music") || norm.contains("youtube müzik") || norm.contains("müzik aç") ||
            norm.contains("muzik ac") || norm.contains("şarkı aç") || norm.contains("sarki ac") ||
            norm.contains("müziği aç") || norm.contains("muzigi ac")
        ) {
            return GevezeIntent.OpenYouTubeMusic
        }

        // YouTube video ("youtube aç", "video aç")
        if (norm.contains("youtube") || norm.contains("video aç") || norm.contains("video ac")) {
            return GevezeIntent.OpenYouTube
        }

        // Next / Previous channel
        if (norm.contains("sonraki kanal") || norm.contains("sıradaki") || norm.contains("kanal değiştir") || norm.contains("sonraki radyo")) {
            return GevezeIntent.NextChannel
        }
        if (norm.contains("önceki kanal") || norm.contains("onceki kanal") || norm.contains("önceki radyo")) {
            return GevezeIntent.PreviousChannel
        }

        // Specific TV / Radio keywords
        val knownTvTokens = listOf("trt", "ntv", "cnn", "habertürk", "haberturk", "show tv", "atv", "kanal d", "star tv", "fox", "now tv", "a haber", "televizyon", "tv")
        if (knownTvTokens.any { norm.contains(it) }) {
            val cleaned = norm.replace("televizyon aç", "").replace("televizyonu aç", "")
                .replace("tv aç", "").replace("aç", "").replace("ac", "").trim()
            return GevezeIntent.PlayTv(cleaned.takeIf { it.length >= 2 })
        }

        val knownRadioTokens = listOf("radyo", "powertürk", "powerturk", "power fm", "kral pop", "kral fm", "süper fm", "super fm", "metro fm", "joy fm", "alem fm", "number one", "best fm", "virgin", "slow türk", "baba radyo")
        if (knownRadioTokens.any { norm.contains(it) }) {
            val cleaned = norm.replace("radyoyu aç", "").replace("radyo aç", "")
                .replace("radyo", "").replace("aç", "").replace("ac", "").trim()
            return GevezeIntent.PlayRadio(cleaned.takeIf { it.length >= 2 })
        }

        // Playback pause / resume / mute
        if (norm.contains("durdur") || norm.contains("duraklat") || norm.contains("kapat sesi") ||
            norm.contains("devam et") || norm.contains("oynat") || norm.contains("çal")
        ) {
            return GevezeIntent.TogglePlayPause
        }
        if (norm.contains("sessiz") || norm.contains("sesi kapat") || norm.contains("sus")) {
            return GevezeIntent.MuteVoice
        }

        // Vehicle Gear & OBD-II diagnostics page
        if (norm.contains("vites") || norm.contains("obd") || norm.contains("araç bilgi") ||
            norm.contains("arac bilgi") || norm.contains("arıza kod") || norm.contains("ariza kod") ||
            norm.contains("motor devri") || norm.contains("hararet") || norm.contains("akü voltaj")
        ) {
            return GevezeIntent.OpenObd
        }

        // Dashboard / Map return
        if (norm.contains("ana sayfa") || norm.contains("anasayfa") || norm.contains("kokpit") ||
            norm.contains("haritaya dön") || norm.contains("haritayı aç") || norm.contains("harita aç")
        ) {
            return GevezeIntent.OpenDashboard
        }

        // Weather readout
        if (norm.contains("hava nasıl") || norm.contains("hava durumu") || norm.contains("sıcaklık") || norm.contains("kaç derece")) {
            return GevezeIntent.ReadWeather
        }

        // Break taken
        if (norm.contains("mola verdim") || norm.contains("molayı sıfırla") || norm.contains("dinlendim")) {
            return GevezeIntent.MarkBreakTaken
        }

        // Theme commands
        if (norm.contains("temayı değiştir") || norm.contains("tema değiştir") || norm.contains("farklı tema")) {
            return GevezeIntent.NextTheme
        }
        if (norm.contains("temaları aç") || norm.contains("tema seç")) {
            return GevezeIntent.OpenThemes
        }

        // Default: forward open-ended Turkish speech straight to Geveze AI Co-Pilot!
        return GevezeIntent.AskAi(trimmed)
    }

    private fun extractNavigationTarget(norm: String): String? {
        // Direct POI shortcuts
        if (norm.contains("benzinlik") || norm.contains("akaryakıt") || norm.contains("akaryakit") || norm.contains("yakıt")) {
            return "akaryakıt istasyonu"
        }
        if (norm.contains("dinlenme tesisi") || norm.contains("mola yeri") || norm.contains("kahve")) {
            return "dinlenme tesisi"
        }
        if (norm.contains("hastane") || norm.contains("acil")) {
            return "hastane"
        }

        val patterns = listOf(
            Regex("""(.+?)\s*(?:'ya|'ye|'a|'e|ya|ye)?\s*(?:gitmek istiyorum|gidelim|git|götür|gotur|rota çiz|rota ciz|yol tarifi al|yol tarifi ver|yol tarifi|navigasyon aç|navigasyon)$"""),
            Regex("""^(?:beni|bizi)\s+(.+?)\s*(?:'ya|'ye|'a|'e|ya|ye)?\s*(?:götür|gotur|git)$"""),
            Regex("""^(?:rota|navigasyon|yol tarifi)\s+(.+)$"""),
        )
        for (regex in patterns) {
            val match = regex.find(norm)
            val rawDest = match?.groupValues?.getOrNull(1)?.trim() ?: continue
            val cleaned = cleanTurkishDestinationSuffix(rawDest)
            if (cleaned.length >= 2 && cleaned !in setOf("geri", "buraya", "ileri", "eve")) {
                return cleaned
            }
        }
        return null
    }

    private fun cleanTurkishDestinationSuffix(input: String): String {
        var s = input
            .replace("beni ", "")
            .replace("bizi ", "")
            .replace("şehir ", "")
            .replace("şehrine ", "")
            .replace("için ", "")
            .trim('\'', '"', ' ', ',', '.')
        // Strip common Turkish dative suffixes ("ankara'ya" -> "ankara", "ankaraya" -> "ankara", "istanbul'a" -> "istanbul")
        if (s.contains("'")) {
            s = s.substringBefore("'").trim()
        } else {
            val commonSuffixes = listOf("ya", "ye", "na", "ne")
            for (sfx in commonSuffixes) {
                if (s.length > 5 && s.endsWith(sfx)) {
                    s = s.dropLast(sfx.length)
                    break
                }
            }
            if (s.length > 5 && (s.endsWith("a") || s.endsWith("e"))) {
                // Handle cities like "istanbula" -> "istanbul", "izmire" -> "izmir", "bursaya" handled above
                val stem = s.dropLast(1)
                val knownCities = listOf("istanbul", "izmir", "ankara", "bursa", "antalya", "adana", "konya", "trabzon", "samsun", "eskisehir", "eskişehir", "gaziantep", "kayseri", "mersin", "diyarbakir", "diyarbakır", "tekirdag", "tekirdağ", "bodrum", "marmaris", "fethiye", "kocaeli", "izmit", "sakarya", "yalova", "canakkale", "çanakkale", "mugla", "muğla", "aydin", "aydın", "denizli", "malatya", "erzurum", "van", "sivas", "balikesir", "balıkesir", "hatay", "taksim", "kadikoy", "kadıköy", "besiktas", "beşiktaş", "kizilay", "kızılay")
                if (knownCities.any { stem.equals(it, ignoreCase = true) }) {
                    s = stem
                }
            }
        }
        return s.trim()
    }

    private fun normalize(input: String): String {
        return input.lowercase(tr)
            .replace(Regex("""[.,!?;:]+"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }
}

/**
 * Manages Android SpeechRecognizer on the main thread for hands-free "Hey Geveze"
 * wake-word standby + active Turkish command recognition.
 */
class GevezeVoiceAssistant(
    private val context: Context,
    private val onWakeDetectedOnly: () -> Unit,
    private val onCommandRecognized: (String) -> Unit,
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var isAppInForeground = true
    private var isDestroyed = false
    private var restartRunnable: Runnable? = null

    private val _state = MutableStateFlow(
        VoiceAssistantState(
            speechAvailable = SpeechRecognizer.isRecognitionAvailable(context),
        ),
    )
    val state: StateFlow<VoiceAssistantState> = _state.asStateFlow()

    fun hasMicPermission(): Boolean {
        return ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
    }

    fun setWakeModeEnabled(enabled: Boolean) {
        mainHandler.post {
            _state.update { it.copy(wakeModeEnabled = enabled, errorMessage = null) }
            if (enabled) {
                if (!hasMicPermission()) {
                    _state.update {
                        it.copy(
                            wakeModeEnabled = false,
                            phase = VoicePhase.ERROR,
                            errorMessage = "Hey Geveze için mikrofon izni gerekli.",
                        )
                    }
                    return@post
                }
                if (isAppInForeground) {
                    startListeningInternal(isCommandPhase = false)
                }
            } else {
                cancelPendingRestart()
                stopRecognizer()
                _state.update { it.copy(phase = VoicePhase.IDLE, soundLevel = 0f, liveTranscript = "") }
            }
        }
    }

    fun triggerManualCommand() {
        mainHandler.post {
            if (!hasMicPermission()) {
                _state.update {
                    it.copy(
                        phase = VoicePhase.ERROR,
                        errorMessage = "Sesli komut için mikrofon izni gerekli.",
                    )
                }
                return@post
            }
            cancelPendingRestart()
            startListeningInternal(isCommandPhase = true)
        }
    }

    fun listenForFollowUpCommand(delayMs: Long = 900L) {
        mainHandler.post {
            cancelPendingRestart()
            val runnable = Runnable {
                if (!isDestroyed && isAppInForeground && hasMicPermission()) {
                    startListeningInternal(isCommandPhase = true)
                }
            }
            restartRunnable = runnable
            mainHandler.postDelayed(runnable, delayMs)
        }
    }

    fun showReply(reply: String, autoReturnToWakeMs: Long = 4500L) {
        mainHandler.post {
            _state.update {
                it.copy(
                    phase = VoicePhase.SPEAKING,
                    lastReply = reply,
                    soundLevel = 0f,
                    errorMessage = null,
                )
            }
            cancelPendingRestart()
            val runnable = Runnable {
                if (isDestroyed) return@Runnable
                if (_state.value.wakeModeEnabled && isAppInForeground && hasMicPermission()) {
                    startListeningInternal(isCommandPhase = false)
                } else {
                    _state.update { it.copy(phase = VoicePhase.IDLE) }
                }
            }
            restartRunnable = runnable
            mainHandler.postDelayed(runnable, autoReturnToWakeMs)
        }
    }

    fun showProcessing(transcript: String) {
        mainHandler.post {
            _state.update {
                it.copy(
                    phase = VoicePhase.PROCESSING,
                    liveTranscript = transcript,
                    soundLevel = 0f,
                )
            }
        }
    }

    fun dismissOverlay() {
        mainHandler.post {
            cancelPendingRestart()
            if (_state.value.phase == VoicePhase.COMMAND_LISTENING) {
                stopRecognizer()
            }
            if (_state.value.wakeModeEnabled && isAppInForeground && hasMicPermission()) {
                scheduleWakeRestart(600L)
            } else {
                _state.update {
                    it.copy(
                        phase = VoicePhase.IDLE,
                        liveTranscript = "",
                        errorMessage = null,
                        soundLevel = 0f,
                    )
                }
            }
        }
    }

    fun onAppPaused() {
        isAppInForeground = false
        mainHandler.post {
            cancelPendingRestart()
            stopRecognizer()
            _state.update { it.copy(phase = VoicePhase.IDLE, soundLevel = 0f) }
        }
    }

    fun onAppResumed() {
        isAppInForeground = true
        mainHandler.post {
            if (_state.value.wakeModeEnabled && hasMicPermission() && !isDestroyed) {
                scheduleWakeRestart(500L)
            }
        }
    }

    private fun startListeningInternal(isCommandPhase: Boolean) {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            _state.update {
                it.copy(
                    speechAvailable = false,
                    phase = VoicePhase.ERROR,
                    errorMessage = "Cihazda Türkçe ses tanıma servisi bulunamadı.",
                )
            }
            return
        }

        stopRecognizer()

        val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
        speechRecognizer = recognizer
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                _state.update {
                    it.copy(
                        phase = if (isCommandPhase) VoicePhase.COMMAND_LISTENING else VoicePhase.WAKE_LISTENING,
                        liveTranscript = if (isCommandPhase) "" else it.liveTranscript,
                        errorMessage = null,
                    )
                }
            }

            override fun onBeginningOfSpeech() = Unit

            override fun onRmsChanged(rmsdB: Float) {
                val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                if (_state.value.phase == VoicePhase.COMMAND_LISTENING) {
                    _state.update { it.copy(soundLevel = normalized) }
                }
            }

            override fun onBufferReceived(buffer: ByteArray?) = Unit

            override fun onEndOfSpeech() {
                _state.update { it.copy(soundLevel = 0f) }
            }

            override fun onError(error: Int) {
                if (isDestroyed) return
                when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH,
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT,
                    -> {
                        if (isCommandPhase) {
                            _state.update {
                                it.copy(
                                    phase = if (it.wakeModeEnabled) VoicePhase.WAKE_LISTENING else VoicePhase.IDLE,
                                    soundLevel = 0f,
                                )
                            }
                        }
                        if (_state.value.wakeModeEnabled && isAppInForeground) {
                            scheduleWakeRestart(450L)
                        }
                    }
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                        _state.update {
                            it.copy(
                                wakeModeEnabled = false,
                                phase = VoicePhase.ERROR,
                                errorMessage = "Mikrofon izni verilmedi.",
                                soundLevel = 0f,
                            )
                        }
                    }
                    else -> {
                        if (isCommandPhase) {
                            _state.update {
                                it.copy(
                                    phase = VoicePhase.ERROR,
                                    errorMessage = "Sesi anlayamadım, tekrar deneyin.",
                                    soundLevel = 0f,
                                )
                            }
                            scheduleWakeRestart(2200L)
                        } else if (_state.value.wakeModeEnabled && isAppInForeground) {
                            scheduleWakeRestart(1100L)
                        }
                    }
                }
            }

            override fun onResults(results: Bundle?) {
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                val best = matches.firstOrNull()?.trim().orEmpty()
                if (best.isEmpty()) {
                    if (_state.value.wakeModeEnabled && isAppInForeground) {
                        scheduleWakeRestart(350L)
                    } else {
                        _state.update { it.copy(phase = VoicePhase.IDLE) }
                    }
                    return
                }
                handleSpokenResult(best, isCommandPhase)
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.trim()
                    .orEmpty()
                if (partial.isEmpty()) return

                if (isCommandPhase) {
                    _state.update { it.copy(liveTranscript = partial) }
                } else {
                    // Quick wake detection from partial text makes "Hey Geveze" feel instant!
                    val trailing = GevezeCommandParser.extractCommandAfterWakeWord(partial)
                    if (trailing != null && trailing.isEmpty()) {
                        _state.update { it.copy(liveTranscript = "Hey Geveze…") }
                    }
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "tr-TR")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "tr-TR")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
            if (!isCommandPhase) {
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1400L)
            }
        }
        runCatching { recognizer.startListening(intent) }.onFailure {
            _state.update { st ->
                st.copy(
                    phase = VoicePhase.ERROR,
                    errorMessage = "Ses tanıma başlatılamadı.",
                )
            }
        }
    }

    private fun handleSpokenResult(text: String, isCommandPhase: Boolean) {
        if (isCommandPhase) {
            // Strip wake prefix if the user repeated "Hey Geveze" during command listening
            val cleaned = GevezeCommandParser.extractCommandAfterWakeWord(text)?.ifBlank { text } ?: text
            showProcessing(cleaned)
            onCommandRecognized(cleaned)
        } else {
            val afterWake = GevezeCommandParser.extractCommandAfterWakeWord(text)
            if (afterWake != null) {
                if (afterWake.isNotBlank()) {
                    // Single-breath utterance like "Hey Geveze Ankara'ya git"
                    showProcessing(afterWake)
                    onCommandRecognized(afterWake)
                } else {
                    // Just "Hey Geveze" — reply "Dinliyorum!" and switch to active command listening
                    _state.update {
                        it.copy(
                            phase = VoicePhase.SPEAKING,
                            liveTranscript = "Hey Geveze",
                            lastReply = "Dinliyorum…",
                        )
                    }
                    onWakeDetectedOnly()
                }
            } else if (_state.value.wakeModeEnabled && isAppInForeground) {
                // Keep listening quietly for the wake word
                scheduleWakeRestart(300L)
            }
        }
    }

    private fun scheduleWakeRestart(delayMs: Long) {
        cancelPendingRestart()
        val runnable = Runnable {
            if (!isDestroyed && isAppInForeground && _state.value.wakeModeEnabled && hasMicPermission()) {
                startListeningInternal(isCommandPhase = false)
            }
        }
        restartRunnable = runnable
        mainHandler.postDelayed(runnable, delayMs)
    }

    private fun cancelPendingRestart() {
        restartRunnable?.let { mainHandler.removeCallbacks(it) }
        restartRunnable = null
    }

    private fun stopRecognizer() {
        runCatching {
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        }
        speechRecognizer = null
    }

    fun release() {
        isDestroyed = true
        mainHandler.post {
            cancelPendingRestart()
            stopRecognizer()
        }
    }
}
