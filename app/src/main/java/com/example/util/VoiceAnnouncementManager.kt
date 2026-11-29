package com.example.util

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.speech.tts.TextToSpeech
import android.util.Log
import com.example.data.preferences.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Application-scoped Voice & Pre-Recorded Audio Announcement manager for GET TAXI.
 *
 * - Plays uploaded Tamil recordings (`res/raw/trip_start_ta.mp3`, `res/raw/trip_end_ta.mp3`)
 *   via MediaPlayer when Tamil voice language is selected and the resources are present.
 * - Preserves automatic TextToSpeech fallback if an audio resource is absent or fails to play.
 * - Lives independently of LocationTrackingService lifecycle so stopping the foreground service
 *   on trip end never cuts off closing passenger voice announcements.
 */
object VoiceAnnouncementManager {

    private const val TAG = "VoiceAnnouncementMgr"

    const val LANG_EN = "en"
    const val LANG_TA = "ta"

    const val RAW_TRIP_START_TA = "trip_start_ta"
    const val RAW_TRIP_END_TA = "trip_end_ta"

    const val EN_START_MESSAGE =
        "Your trip has started. Please fasten your seatbelt and have a safe journey."
    const val TA_START_MESSAGE =
        "சீட் பெல்ட்டை அணிந்து பாதுகாப்பாகப் பயணம் செய்யுங்கள்."

    const val EN_END_MESSAGE =
        "Thank you for travelling with GET TAXI. Before leaving the vehicle, please check that you have all your belongings."
    const val TA_END_MESSAGE =
        "உங்கள் பயணத்திற்கு நன்றி. வாகனத்திலிருந்து இறங்குவதற்கு முன் உங்கள் உடைமைகளைச் சரிபார்த்துக் கொள்ளவும்."

    private val scope: CoroutineScope by lazy {
        CoroutineScope(Dispatchers.Main.immediate + SupervisorJob())
    }
    private val playerLock = Any()

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var tts: TextToSpeech? = null

    @Volatile
    private var mediaPlayer: MediaPlayer? = null

    @Volatile
    private var isInitialized = false

    @Volatile
    private var isInitializing = false

    @Volatile
    private var currentLangCode: String = LANG_EN

    @Volatile
    private var lastSpokenStartKey: String? = null

    @Volatile
    private var lastSpokenEndKey: String? = null

    private data class QueuedSpeech(
        val text: String,
        val langCode: String,
        val utteranceId: String
    )

    private var pendingSpeech: QueuedSpeech? = null

    /**
     * Resolves a raw Tamil audio resource dynamically by name (`trip_start_ta` / `trip_end_ta`)
     * so uploaded files in `app/src/main/res/raw/` are picked up automatically without code edits,
     * while returning `0` cleanly if a file has not been bundled yet.
     */
    internal fun resolveRawAudioResId(context: Context, rawResourceName: String): Int {
        return try {
            context.resources.getIdentifier(rawResourceName, "raw", context.packageName)
        } catch (_: Throwable) {
            0
        }
    }

    internal fun rawResourceNameForEvent(isTripStart: Boolean): String {
        return if (isTripStart) RAW_TRIP_START_TA else RAW_TRIP_END_TA
    }

    fun ensureInitialized(context: Context) {
        val ctx = context.applicationContext
        appContext = ctx
        if (tts != null || isInitializing) return
        synchronized(this) {
            if (tts != null || isInitializing) return
            isInitializing = true
            try {
                tts = TextToSpeech(ctx) { status ->
                    isInitializing = false
                    if (status == TextToSpeech.SUCCESS) {
                        isInitialized = true
                        tts?.setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                                .build()
                        )
                        Log.d(TAG, "Application TTS initialized successfully")
                        val queued = pendingSpeech
                        pendingSpeech = null
                        if (queued != null) {
                            speakNowTts(queued.text, queued.langCode, queued.utteranceId)
                        }
                    } else {
                        isInitialized = false
                        Log.e(TAG, "Application TTS initialization failed with status=$status")
                    }
                }
            } catch (t: Throwable) {
                isInitializing = false
                isInitialized = false
                Log.e(TAG, "Exception while initializing TextToSpeech", t)
            }
        }
    }

    fun setLanguageCode(languageCode: String) {
        currentLangCode = normalizeLanguageCode(languageCode)
    }

    fun normalizeLanguageCode(languageCode: String?): String {
        return if (languageCode?.trim()?.lowercase(Locale.US) == LANG_TA) LANG_TA else LANG_EN
    }

    fun phraseForTripStart(languageCode: String): String {
        return if (normalizeLanguageCode(languageCode) == LANG_TA) TA_START_MESSAGE else EN_START_MESSAGE
    }

    fun phraseForTripEnd(languageCode: String): String {
        return if (normalizeLanguageCode(languageCode) == LANG_TA) TA_END_MESSAGE else EN_END_MESSAGE
    }

    fun announceTripStart(context: Context, tripKey: String) {
        val ctx = context.applicationContext
        appContext = ctx
        val key = tripKey.ifBlank { "active_start" }
        if (lastSpokenStartKey == key) return
        lastSpokenStartKey = key
        lastSpokenEndKey = null

        ensureInitialized(ctx)
        scope.launch {
            val repo = SettingsRepository(ctx)
            val audioOn = runCatching { repo.audioEnabled.first() }.getOrDefault(true)
            if (!audioOn) return@launch
            val lang = runCatching { repo.voiceAnnouncementLanguage.first() }.getOrDefault(currentLangCode)
            currentLangCode = normalizeLanguageCode(lang)
            val message = phraseForTripStart(currentLangCode)
            dispatchAnnouncement(
                context = ctx,
                isTripStart = true,
                text = message,
                langCode = currentLangCode,
                utteranceId = "gt_trip_start_$key"
            )
        }
    }

    fun announceTripEnd(context: Context, tripKey: String) {
        val ctx = context.applicationContext
        appContext = ctx
        val key = tripKey.ifBlank { "active_end" }
        if (lastSpokenEndKey == key) return
        lastSpokenEndKey = key

        ensureInitialized(ctx)
        scope.launch {
            val repo = SettingsRepository(ctx)
            val audioOn = runCatching { repo.audioEnabled.first() }.getOrDefault(true)
            if (!audioOn) return@launch
            val lang = runCatching { repo.voiceAnnouncementLanguage.first() }.getOrDefault(currentLangCode)
            currentLangCode = normalizeLanguageCode(lang)
            val message = phraseForTripEnd(currentLangCode)
            dispatchAnnouncement(
                context = ctx,
                isTripStart = false,
                text = message,
                langCode = currentLangCode,
                utteranceId = "gt_trip_end_$key"
            )
        }
    }

    fun resetDeduplication() {
        lastSpokenStartKey = null
        lastSpokenEndKey = null
    }

    fun stopActiveAudio() {
        synchronized(playerLock) {
            stopAndReleaseMediaPlayerLocked()
        }
        runCatching { tts?.stop() }
    }

    private fun dispatchAnnouncement(
        context: Context,
        isTripStart: Boolean,
        text: String,
        langCode: String,
        utteranceId: String
    ) {
        val normalized = normalizeLanguageCode(langCode)
        if (normalized == LANG_TA) {
            val rawName = rawResourceNameForEvent(isTripStart)
            val resId = resolveRawAudioResId(context, rawName)
            if (resId != 0) {
                val started = playRawAudio(context, resId, text, normalized, utteranceId)
                if (started) return
            } else {
                Log.w(TAG, "Raw Tamil audio res/raw/$rawName.mp3 not found; falling back to TTS")
            }
        }
        enqueueOrSpeakTts(context, text, normalized, utteranceId)
    }

    private fun playRawAudio(
        context: Context,
        resId: Int,
        fallbackText: String,
        langCode: String,
        utteranceId: String
    ): Boolean {
        synchronized(playerLock) {
            // Prevent overlapping announcements from either MediaPlayer or TTS
            pendingSpeech = null
            runCatching { tts?.stop() }
            stopAndReleaseMediaPlayerLocked()

            var player: MediaPlayer? = null
            return try {
                val afd = context.resources.openRawResourceFd(resId)
                if (afd == null) {
                    Log.w(TAG, "Unable to open raw audio FD for resId=$resId; falling back to TTS")
                    return false
                }
                player = MediaPlayer()
                mediaPlayer = player
                player.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                try {
                    player.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                } finally {
                    runCatching { afd.close() }
                }

                player.setOnPreparedListener { mp ->
                    synchronized(playerLock) {
                        if (mediaPlayer === mp) {
                            runCatching { mp.start() }.onFailure { err ->
                                Log.w(TAG, "MediaPlayer start failed; falling back to TTS", err)
                                releaseSpecificPlayerLocked(mp)
                                enqueueOrSpeakTts(context, fallbackText, langCode, utteranceId)
                            }
                        } else {
                            releasePlayerSafely(mp)
                        }
                    }
                }
                player.setOnCompletionListener { mp ->
                    synchronized(playerLock) {
                        releaseSpecificPlayerLocked(mp)
                    }
                }
                player.setOnErrorListener { mp, what, extra ->
                    Log.w(TAG, "MediaPlayer error what=$what extra=$extra for $utteranceId; falling back to TTS")
                    synchronized(playerLock) {
                        releaseSpecificPlayerLocked(mp)
                    }
                    enqueueOrSpeakTts(context, fallbackText, langCode, utteranceId)
                    true
                }
                player.prepareAsync()
                true
            } catch (t: Throwable) {
                Log.w(TAG, "Failed preparing raw audio resource $resId; falling back to TTS", t)
                player?.let { releaseSpecificPlayerLocked(it) }
                false
            }
        }
    }

    private fun stopAndReleaseMediaPlayerLocked() {
        val current = mediaPlayer
        mediaPlayer = null
        if (current != null) {
            releasePlayerSafely(current)
        }
    }

    private fun releaseSpecificPlayerLocked(player: MediaPlayer) {
        if (mediaPlayer === player) {
            mediaPlayer = null
        }
        releasePlayerSafely(player)
    }

    private fun releasePlayerSafely(player: MediaPlayer) {
        runCatching { if (player.isPlaying) player.stop() }
        runCatching { player.reset() }
        runCatching { player.release() }
    }

    private fun enqueueOrSpeakTts(
        context: Context,
        text: String,
        langCode: String,
        utteranceId: String
    ) {
        synchronized(playerLock) {
            stopAndReleaseMediaPlayerLocked()
        }
        if (!isInitialized || tts == null) {
            pendingSpeech = QueuedSpeech(text, langCode, utteranceId)
            ensureInitialized(context)
            return
        }
        speakNowTts(text, langCode, utteranceId)
    }

    private fun speakNowTts(text: String, langCode: String, utteranceId: String) {
        synchronized(playerLock) {
            stopAndReleaseMediaPlayerLocked()
        }
        val engine = tts ?: return
        val normalized = normalizeLanguageCode(langCode)
        val candidates = if (normalized == LANG_TA) {
            listOf(Locale.forLanguageTag("ta-IN"), Locale("ta"))
        } else {
            listOf(Locale.forLanguageTag("en-IN"), Locale.US, Locale.ENGLISH)
        }

        var localeApplied = false
        for (loc in candidates) {
            val availability = runCatching { engine.setLanguage(loc) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
            if (availability != TextToSpeech.LANG_MISSING_DATA && availability != TextToSpeech.LANG_NOT_SUPPORTED) {
                localeApplied = true
                break
            }
        }
        if (!localeApplied) {
            Log.w(TAG, "Preferred TTS locale ($normalized) unavailable on device; using default engine locale")
        }

        engine.setPitch(1.0f)
        engine.setSpeechRate(0.95f)
        val res = runCatching {
            engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        }.getOrElse {
            Log.e(TAG, "TTS speak failed for $utteranceId", it)
            TextToSpeech.ERROR
        }
        if (res == TextToSpeech.ERROR) {
            Log.w(TAG, "TTS speak returned ERROR for $utteranceId")
        }
    }
}
