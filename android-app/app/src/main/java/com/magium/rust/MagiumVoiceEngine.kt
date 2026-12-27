package com.magium.rust

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

data class TtsPrefs(
    val enabled: Boolean = true,               // Show floating TTS bubble next to dock (English)
    val speechRate: Float = 1.0f,              // 0.75f .. 1.45f
    val expressiveVoices: Boolean = true,      // Character voices + situation mood tones
    val autoReadScenes: Boolean = false,       // Auto-start speaking on new scene
    val preferNeuralOnline: Boolean = true,    // Prefer highest-quality HD Neural (-network) models when online
    val narratorAccent: String = "US",         // "US" | "GB" | "AU" (always Male voice)
)

object MagiumTtsPrefs {
    private const val PREF_NAME = "magium_tts_exp_prefs"
    private const val KEY_ENABLED = "tts_enabled"
    private const val KEY_RATE = "tts_rate"
    private const val KEY_EXPRESSIVE = "tts_expressive"
    private const val KEY_AUTO_READ = "tts_auto_read"
    private const val KEY_PREFER_NEURAL = "tts_prefer_neural"
    private const val KEY_NARRATOR_ACCENT = "tts_narrator_accent"

    private val _state = MutableStateFlow(TtsPrefs())
    val state: StateFlow<TtsPrefs> = _state.asStateFlow()
    private var loaded = false

    fun ensureLoaded(context: Context) {
        if (loaded) return
        loaded = true
        val sp = context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        _state.value = TtsPrefs(
            enabled = sp.getBoolean(KEY_ENABLED, true),
            speechRate = sp.getFloat(KEY_RATE, 1.0f).coerceIn(0.75f, 1.45f),
            expressiveVoices = sp.getBoolean(KEY_EXPRESSIVE, true),
            autoReadScenes = sp.getBoolean(KEY_AUTO_READ, false),
            preferNeuralOnline = sp.getBoolean(KEY_PREFER_NEURAL, true),
            narratorAccent = sp.getString(KEY_NARRATOR_ACCENT, "US") ?: "US",
        )
    }

    fun update(context: Context, transform: (TtsPrefs) -> TtsPrefs) {
        ensureLoaded(context)
        val next = transform(_state.value)
        _state.value = next
        context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ENABLED, next.enabled)
            .putFloat(KEY_RATE, next.speechRate)
            .putBoolean(KEY_EXPRESSIVE, next.expressiveVoices)
            .putBoolean(KEY_AUTO_READ, next.autoReadScenes)
            .putBoolean(KEY_PREFER_NEURAL, next.preferNeuralOnline)
            .putString(KEY_NARRATOR_ACCENT, next.narratorAccent)
            .apply()
    }
}

enum class VoiceGender { MALE, FEMALE }

// Subtle, human-natural modulation multipliers (avoids robotic vocoder stretching!)
enum class SituationMood(
    val label: String,
    val pitchMul: Float,
    val rateMul: Float,
    val volume: Float,
) {
    CALM("Calm", 1.00f, 1.00f, 0.94f),
    SHOUTING("Urgent", 1.05f, 1.08f, 1.00f),
    WHISPERING("Whisper", 0.96f, 0.89f, 0.62f),
    COMBAT("Tense", 1.03f, 1.09f, 0.98f),
    PLAYFUL("Playful", 1.04f, 1.04f, 0.95f),
    SOMBER("Somber", 0.95f, 0.88f, 0.85f),
    ANGRY("Fierce", 0.93f, 1.04f, 1.00f),
    EERIE("Eerie", 0.95f, 0.90f, 0.90f),
    QUESTIONING("Curious", 1.03f, 0.99f, 0.94f),
}

data class CharacterVoiceProfile(
    val name: String,
    val gender: VoiceGender,
    val basePitch: Float,          // Kept tightly in 0.87..1.13 for natural human timbre
    val baseRate: Float,
    val voiceSlot: Int,
    val preferredRegion: String = "US", // "US", "GB", "AU"
    val defaultMood: SituationMood = SituationMood.CALM,
)

data class SpeechSegment(
    val paragraphIndex: Int,
    val speaker: String,
    val isDialogue: Boolean,
    val mood: SituationMood,
    val text: String,
    val pauseAfterMs: Long,
)

data class VoicePlaybackState(
    val isReady: Boolean = false,
    val isPlaying: Boolean = false,
    val isPaused: Boolean = false,
    val currentSpeaker: String = "Narrator",
    val currentMood: SituationMood = SituationMood.CALM,
    val activeParagraphIndex: Int = -1,
    val totalParagraphs: Int = 0,
    val sceneId: String = "",
    val availableEnglishVoices: Int = 0,
    val hdNeuralVoicesCount: Int = 0,
    val narratorVoiceLabel: String = "Male Neural",
    val error: String? = null,
)

/**
 * Experimental English Character-Voice & Situational-Tone Text-to-Speech Engine.
 *
 * - Uses the highest-quality HD Neural voices available on the device (prioritizing Google
 *   WaveNet/Neural -network & QUALITY_VERY_HIGH local neural models, with automatic offline fallback).
 * - Always assigns a natural Male voice to the Narrator (US/UK/AU selectable).
 * - Splits English prose into narration & character dialogue, attributes speakers across 30+
 *   Magium characters, and applies subtle, human-natural tone/pace/volume expression per situation.
 */
class MagiumVoiceEngine(context: Context) {
    private val appContext = context.applicationContext
    private val _playback = MutableStateFlow(VoicePlaybackState())
    val playback: StateFlow<VoicePlaybackState> = _playback.asStateFlow()

    private var tts: TextToSpeech? = null
    private var maleNeuralOnline: List<Voice> = emptyList()
    private var femaleNeuralOnline: List<Voice> = emptyList()
    private var maleLocalBest: List<Voice> = emptyList()
    private var femaleLocalBest: List<Voice> = emptyList()
    private var allUsableEnVoices: List<Voice> = emptyList()
    private var networkFallbackActive: Boolean = false

    private var currentSegments: List<SpeechSegment> = emptyList()
    private var currentIndex: Int = 0
    private var currentParagraphs: List<String> = emptyList()
    private var currentSceneId: String = ""
    private var activeGeneration: Long = 0L

    // Natural human-range pitch & cadence profiles paired with distinct Neural voice slots
    private val characterCast: Map<String, CharacterVoiceProfile> = listOf(
        // Narrator is ALWAYS a natural, warm storytelling Male voice
        CharacterVoiceProfile("Narrator", VoiceGender.MALE, 0.96f, 0.99f, 0, "US"),
        CharacterVoiceProfile("Barry", VoiceGender.MALE, 1.03f, 1.03f, 1, "US"),
        CharacterVoiceProfile("Daren", VoiceGender.MALE, 0.91f, 0.95f, 0, "GB"),
        CharacterVoiceProfile("Hadrik", VoiceGender.MALE, 0.87f, 0.96f, 0, "AU"),
        CharacterVoiceProfile("Eiden", VoiceGender.MALE, 0.95f, 0.90f, 1, "GB", SituationMood.EERIE),
        CharacterVoiceProfile("Kate", VoiceGender.FEMALE, 0.99f, 1.01f, 0, "US"),
        CharacterVoiceProfile("Rose", VoiceGender.FEMALE, 1.05f, 0.95f, 0, "GB"),
        CharacterVoiceProfile("Flower", VoiceGender.FEMALE, 1.13f, 1.08f, 1, "US", SituationMood.PLAYFUL),
        CharacterVoiceProfile("Illuna", VoiceGender.FEMALE, 0.92f, 0.94f, 1, "GB"),
        CharacterVoiceProfile("Arraka", VoiceGender.FEMALE, 1.09f, 1.09f, 0, "AU", SituationMood.PLAYFUL),
        CharacterVoiceProfile("Melindra", VoiceGender.FEMALE, 1.07f, 1.05f, 2, "US", SituationMood.PLAYFUL),
        CharacterVoiceProfile("Leila", VoiceGender.FEMALE, 1.04f, 0.93f, 1, "GB"),
        CharacterVoiceProfile("Diane", VoiceGender.FEMALE, 1.00f, 0.98f, 2, "GB"),
        CharacterVoiceProfile("Meridith", VoiceGender.FEMALE, 0.95f, 0.95f, 1, "GB"),
        CharacterVoiceProfile("Eleya", VoiceGender.FEMALE, 0.93f, 0.92f, 2, "GB", SituationMood.EERIE),
        CharacterVoiceProfile("Ella", VoiceGender.FEMALE, 1.11f, 1.04f, 1, "US"),
        CharacterVoiceProfile("Cutthroat Dave", VoiceGender.MALE, 0.93f, 1.08f, 1, "AU", SituationMood.ANGRY),
        CharacterVoiceProfile("Tyrath", VoiceGender.MALE, 0.84f, 0.86f, 2, "GB", SituationMood.ANGRY),
        CharacterVoiceProfile("Selkram", VoiceGender.MALE, 0.89f, 0.89f, 2, "GB", SituationMood.EERIE),
        CharacterVoiceProfile("Ulruk", VoiceGender.MALE, 0.88f, 0.93f, 1, "AU"),
        CharacterVoiceProfile("Azarius", VoiceGender.MALE, 0.90f, 0.92f, 0, "GB"),
        CharacterVoiceProfile("Talmak", VoiceGender.MALE, 0.92f, 0.96f, 2, "US", SituationMood.ANGRY),
        CharacterVoiceProfile("Golmyck", VoiceGender.MALE, 0.91f, 0.93f, 0, "GB"),
        CharacterVoiceProfile("Kelrim", VoiceGender.MALE, 0.98f, 1.00f, 1, "US"),
        CharacterVoiceProfile("Gontrok", VoiceGender.MALE, 0.86f, 0.93f, 1, "AU", SituationMood.ANGRY),
        CharacterVoiceProfile("Fyron", VoiceGender.MALE, 0.94f, 1.02f, 2, "US"),
        CharacterVoiceProfile("Billy Bob", VoiceGender.MALE, 1.04f, 1.05f, 1, "AU"),
        CharacterVoiceProfile("Golden Fox", VoiceGender.FEMALE, 0.94f, 0.91f, 2, "GB", SituationMood.EERIE),
        CharacterVoiceProfile("Bruce", VoiceGender.MALE, 0.92f, 0.98f, 2, "US"),
        CharacterVoiceProfile("Wilhelm", VoiceGender.MALE, 0.93f, 0.96f, 1, "GB"),
        CharacterVoiceProfile("Nolderan", VoiceGender.MALE, 0.90f, 0.92f, 0, "GB"),
        CharacterVoiceProfile("Albert", VoiceGender.MALE, 0.96f, 1.00f, 1, "US"),
        CharacterVoiceProfile("Henry", VoiceGender.MALE, 0.94f, 0.97f, 2, "US"),
        CharacterVoiceProfile("Zack", VoiceGender.MALE, 1.02f, 1.03f, 1, "US"),
    ).associateBy { it.name }

    private val castNamesOrdered: List<String> = characterCast.keys
        .filter { it != "Narrator" }
        .sortedByDescending { it.length }

    private val speechVerbs = setOf(
        "said", "says", "asked", "asks", "replied", "replies", "answered", "answers",
        "shouted", "shouts", "yelled", "yells", "screamed", "screams", "roared", "roars",
        "whispered", "whispers", "murmured", "murmurs", "muttered", "mutters", "hissed", "hisses",
        "laughed", "laughs", "giggled", "giggles", "chuckled", "chuckles", "cackled", "cackles",
        "snapped", "snaps", "growled", "growls", "snarled", "snarls", "warned", "warns",
        "sighed", "sighs", "added", "adds", "continued", "continues", "interrupted", "interrupts",
        "exclaimed", "exclaims", "called", "calls", "cried", "cries", "told", "tells",
        "teased", "teases", "joked", "jokes", "smirked", "grinned", "stammered", "demanded",
        "pleaded", "begged", "scoffed", "snorted", "explained", "explains", "mumbled", "bellowed",
    )

    // Verified Android Google Speech Services English neural voice IDs (ranked by naturalness)
    // Male: iom (warm US neural), tpd (deep US neural), iol (clear young US neural),
    //       gbd (deep UK neural), gbb (smooth UK neural), rjs (refined UK neural),
    //       afb (warm AU neural), afd (bold AU neural), end/ene (IN male)
    private val knownMalePriority = listOf(
        "iom", "gbd", "tpd", "iol", "gbb", "rjs", "afb", "afd", "end", "ene",
        "male", "guy", "andrew", "ryan", "christopher", "brian", "daniel", "arthur", "william",
    )
    // Female: tpf (warm US neural), iob (clear US neural), tpc (expressive US neural),
    //         gba (gentle UK neural), gbc (poised UK neural), gbg (refined UK neural),
    //         afa (lively AU neural), afc (bright AU neural), ena/enc (IN female)
    private val knownFemalePriority = listOf(
        "tpf", "gba", "iob", "tpc", "gbc", "gbg", "afa", "afc", "ena", "enc",
        "female", "aria", "jenny", "sonia", "natasha", "sfg",
    )
    // Older legacy formant voices to demote whenever modern neural voices exist
    private val legacyRoboticTokens = listOf("sfg", "espeak", "pico")

    init {
        MagiumTtsPrefs.ensureLoaded(appContext)
        initTts()
    }

    private fun initTts() {
        runCatching {
            tts = TextToSpeech(appContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    val engine = tts ?: return@TextToSpeech
                    engine.language = Locale.US
                    discoverBestEnglishVoices(engine)
                    engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {}
                        override fun onDone(utteranceId: String?) {
                            val parts = utteranceId?.split(":") ?: return
                            val gen = parts.getOrNull(0)?.toLongOrNull() ?: return
                            val kind = parts.getOrNull(1) ?: return
                            if (gen != activeGeneration) return
                            if (kind == "seg") {
                                val segIdx = parts.getOrNull(2)?.toIntOrNull() ?: return
                                val seg = currentSegments.getOrNull(segIdx)
                                val pause = seg?.pauseAfterMs ?: 0L
                                if (pause > 0L && segIdx + 1 < currentSegments.size) {
                                    engine.playSilentUtterance(pause, TextToSpeech.QUEUE_FLUSH, "$gen:pause:$segIdx")
                                } else {
                                    advanceTo(segIdx + 1, gen)
                                }
                            } else if (kind == "pause") {
                                val segIdx = parts.getOrNull(2)?.toIntOrNull() ?: return
                                advanceTo(segIdx + 1, gen)
                            }
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            handleUtteranceError(utteranceId)
                        }

                        override fun onError(utteranceId: String?, errorCode: Int) {
                            handleUtteranceError(utteranceId)
                        }
                    })
                    val narratorVoice = pickVoiceFor(
                        characterCast["Narrator"]!!.copy(preferredRegion = MagiumTtsPrefs.state.value.narratorAccent),
                    )
                    _playback.value = _playback.value.copy(
                        isReady = true,
                        availableEnglishVoices = allUsableEnVoices.size,
                        hdNeuralVoicesCount = allUsableEnVoices.count { isHighQualityNeural(it) },
                        narratorVoiceLabel = formatVoiceLabel(narratorVoice),
                        error = null,
                    )
                } else {
                    _playback.value = _playback.value.copy(
                        isReady = false,
                        error = "Text-to-Speech engine unavailable on this device",
                    )
                }
            }
        }.onFailure { err ->
            _playback.value = _playback.value.copy(
                isReady = false,
                error = err.message ?: "TTS initialization failed",
            )
        }
    }

    private fun handleUtteranceError(utteranceId: String?) {
        val parts = utteranceId?.split(":") ?: return
        val gen = parts.getOrNull(0)?.toLongOrNull() ?: return
        val kind = parts.getOrNull(1) ?: return
        val segIdx = parts.getOrNull(2)?.toIntOrNull() ?: return
        if (gen != activeGeneration) return

        // If an online HD neural voice failed (e.g., offline), immediately fall back to best local neural & retry!
        if (kind == "seg" && !networkFallbackActive && MagiumTtsPrefs.state.value.preferNeuralOnline) {
            networkFallbackActive = true
            speakSegment(segIdx, gen)
        } else {
            advanceTo(segIdx + 1, gen)
        }
    }

    private fun isHighQualityNeural(v: Voice): Boolean {
        val lower = v.name.lowercase(Locale.US)
        if (legacyRoboticTokens.any { lower.contains(it) }) return false
        return v.quality >= Voice.QUALITY_HIGH || lower.contains("network") || lower.contains("neural") || lower.contains("wavenet")
    }

    private fun voiceNaturalnessScore(v: Voice, priorityTokens: List<String>): Int {
        val lower = v.name.lowercase(Locale.US)
        var score = v.quality // 100..500 (QUALITY_VERY_HIGH = 500, QUALITY_HIGH = 400)
        if (lower.contains("network") || lower.contains("neural") || lower.contains("wavenet")) score += 160
        if (legacyRoboticTokens.any { lower.contains(it) }) score -= 250
        val idx = priorityTokens.indexOfFirst { lower.contains(it) }
        if (idx >= 0) score += (40 - idx).coerceAtLeast(5)
        // Slight preference for lower latency within same quality tier
        score -= (v.latency / 100)
        return score
    }

    private fun discoverBestEnglishVoices(engine: TextToSpeech) {
        val raw = runCatching { engine.voices.orEmpty() }.getOrDefault(emptySet())
        val usable = raw.filter { v ->
            val isEn = v.locale?.language.equals("en", ignoreCase = true)
            val notInstalled = v.features?.contains("notInstalled") == true
            isEn && !notInstalled
        }

        allUsableEnVoices = usable
        val mOnline = ArrayList<Voice>()
        val fOnline = ArrayList<Voice>()
        val mLocal = ArrayList<Voice>()
        val fLocal = ArrayList<Voice>()

        for (v in usable) {
            val lower = v.name.lowercase(Locale.US)
            val feats = v.features.orEmpty().joinToString(" ").lowercase(Locale.US)
            val isMale = knownMalePriority.any { lower.contains(it) } ||
                (feats.contains("male") && !feats.contains("female"))
            val isFemale = !isMale && (knownFemalePriority.any { lower.contains(it) } || feats.contains("female"))

            if (isMale) {
                if (v.isNetworkConnectionRequired) mOnline.add(v) else mLocal.add(v)
            } else if (isFemale) {
                if (v.isNetworkConnectionRequired) fOnline.add(v) else fLocal.add(v)
            }
        }

        // Sort each pool strictly by highest human-like Neural quality first!
        maleNeuralOnline = mOnline.sortedByDescending { voiceNaturalnessScore(it, knownMalePriority) }
        femaleNeuralOnline = fOnline.sortedByDescending { voiceNaturalnessScore(it, knownFemalePriority) }
        maleLocalBest = mLocal.sortedByDescending { voiceNaturalnessScore(it, knownMalePriority) }
        femaleLocalBest = fLocal.sortedByDescending { voiceNaturalnessScore(it, knownFemalePriority) }

        // Ensure fallback pools are populated on custom OEM TTS engines
        if (maleLocalBest.isEmpty() && maleNeuralOnline.isEmpty() && usable.isNotEmpty()) {
            maleLocalBest = usable.sortedByDescending { it.quality }
        }
        if (femaleLocalBest.isEmpty() && femaleNeuralOnline.isEmpty() && usable.isNotEmpty()) {
            femaleLocalBest = usable.sortedByDescending { it.quality }
        }
    }

    private fun pickVoiceFor(profile: CharacterVoiceProfile): Voice? {
        val useOnline = MagiumTtsPrefs.state.value.preferNeuralOnline && !networkFallbackActive
        val primaryPool = when (profile.gender) {
            VoiceGender.MALE -> if (useOnline) {
                (maleNeuralOnline + maleLocalBest).ifEmpty { allUsableEnVoices }
            } else {
                (maleLocalBest + maleNeuralOnline).ifEmpty { allUsableEnVoices }
            }
            VoiceGender.FEMALE -> if (useOnline) {
                (femaleNeuralOnline + femaleLocalBest).ifEmpty { allUsableEnVoices }
            } else {
                (femaleLocalBest + femaleNeuralOnline).ifEmpty { allUsableEnVoices }
            }
        }
        if (primaryPool.isEmpty()) return null

        // Prefer HD neural voices over legacy robotic voices within the gender pool
        val hdOnly = primaryPool.filter { isHighQualityNeural(it) }
        val qualityPool = if (hdOnly.isNotEmpty()) hdOnly else primaryPool

        // Try matching the character's regional accent (US / GB / AU)
        val regional = qualityPool.filter { it.locale?.country.equals(profile.preferredRegion, ignoreCase = true) }
        val chosenPool = if (regional.isNotEmpty()) regional else qualityPool
        return chosenPool[profile.voiceSlot % chosenPool.size]
    }

    private fun formatVoiceLabel(voice: Voice?): String {
        if (voice == null) return "Male Voice"
        val region = when (voice.locale?.country?.uppercase(Locale.US)) {
            "GB" -> "UK"
            "AU" -> "AU"
            "IN" -> "IN"
            else -> "US"
        }
        val tier = when {
            voice.isNetworkConnectionRequired && isHighQualityNeural(voice) -> "HD Neural"
            isHighQualityNeural(voice) -> "Local Neural"
            else -> "Standard"
        }
        return "$region Male · $tier"
    }

    fun refreshNarratorLabel() {
        val narratorProfile = characterCast["Narrator"]!!.copy(
            preferredRegion = MagiumTtsPrefs.state.value.narratorAccent,
        )
        networkFallbackActive = false
        val v = pickVoiceFor(narratorProfile)
        _playback.value = _playback.value.copy(narratorVoiceLabel = formatVoiceLabel(v))
    }

    fun togglePlayPause(sceneId: String, paragraphs: List<String>) {
        val st = _playback.value
        if (st.isPlaying && currentSceneId == sceneId) {
            pause()
        } else if (st.isPaused && currentSceneId == sceneId && currentSegments.isNotEmpty()) {
            resume()
        } else {
            networkFallbackActive = false
            speakScene(sceneId, paragraphs, startParagraph = 0)
        }
    }

    fun speakScene(sceneId: String, paragraphs: List<String>, startParagraph: Int = 0) {
        if (!_playback.value.isReady || paragraphs.isEmpty()) return
        currentSceneId = sceneId
        currentParagraphs = paragraphs
        currentSegments = parseSceneIntoSegments(paragraphs)
        if (currentSegments.isEmpty()) {
            stop()
            return
        }
        val firstSegIdx = currentSegments.indexOfFirst { it.paragraphIndex >= startParagraph }
            .takeIf { it >= 0 } ?: 0
        currentIndex = firstSegIdx
        activeGeneration++
        speakSegment(currentIndex, activeGeneration)
    }

    fun pause() {
        activeGeneration++
        runCatching { tts?.stop() }
        if (_playback.value.isPlaying) {
            _playback.value = _playback.value.copy(isPlaying = false, isPaused = true)
        }
    }

    fun resume() {
        if (currentSegments.isEmpty()) return
        activeGeneration++
        speakSegment(currentIndex.coerceIn(0, currentSegments.lastIndex), activeGeneration)
    }

    fun stop() {
        activeGeneration++
        runCatching { tts?.stop() }
        _playback.value = _playback.value.copy(
            isPlaying = false,
            isPaused = false,
            activeParagraphIndex = -1,
            currentSpeaker = "Narrator",
            currentMood = SituationMood.CALM,
        )
    }

    fun skipNextParagraph() {
        if (currentSegments.isEmpty()) return
        val curPara = currentSegments.getOrNull(currentIndex)?.paragraphIndex ?: -1
        val nextIdx = currentSegments.indexOfFirst { it.paragraphIndex > curPara }
        if (nextIdx >= 0) {
            activeGeneration++
            currentIndex = nextIdx
            speakSegment(currentIndex, activeGeneration)
        } else {
            stop()
        }
    }

    fun skipPrevParagraph() {
        if (currentSegments.isEmpty()) return
        val curPara = currentSegments.getOrNull(currentIndex)?.paragraphIndex ?: 0
        val targetPara = (curPara - 1).coerceAtLeast(0)
        val prevIdx = currentSegments.indexOfFirst { it.paragraphIndex == targetPara }
            .takeIf { it >= 0 } ?: 0
        activeGeneration++
        currentIndex = prevIdx
        speakSegment(currentIndex, activeGeneration)
    }

    fun previewCharacterSample() {
        networkFallbackActive = false
        val sample = listOf(
            "A cool breeze swept across the forest clearing as the tournament began.",
            "\"Watch out, Barry!\" Daren shouted, raising his enchanted blade against the incoming blast of fire.",
            "\"Don't worry, Daren,\" Rose said softly with a gentle smile. \"Everything is going to be alright.\"",
            "\"Hahaha! Oh, this is going to be fun!\" Arraka cackled from inside the amulet.",
        )
        speakScene("__voice_preview__", sample, startParagraph = 0)
    }

    private fun advanceTo(nextIndex: Int, generation: Long) {
        if (generation != activeGeneration) return
        if (nextIndex >= currentSegments.size) {
            _playback.value = _playback.value.copy(
                isPlaying = false,
                isPaused = false,
                activeParagraphIndex = -1,
            )
            return
        }
        currentIndex = nextIndex
        speakSegment(nextIndex, generation)
    }

    private fun speakSegment(index: Int, generation: Long) {
        val engine = tts ?: return
        val seg = currentSegments.getOrNull(index) ?: return
        val prefs = MagiumTtsPrefs.state.value
        val baseProfile = characterCast[seg.speaker] ?: characterCast["Narrator"]!!
        val profile = if (seg.speaker == "Narrator") {
            baseProfile.copy(preferredRegion = prefs.narratorAccent)
        } else {
            baseProfile
        }

        val effectivePitch: Float
        val effectiveRate: Float
        val volume: Float

        if (prefs.expressiveVoices) {
            pickVoiceFor(profile)?.let { v ->
                runCatching { engine.voice = v }
            }
            // Keep pitch strictly in human-natural range (0.82..1.18) so neural models stay lifelike!
            effectivePitch = (profile.basePitch * seg.mood.pitchMul).coerceIn(0.82f, 1.18f)
            effectiveRate = (profile.baseRate * seg.mood.rateMul * prefs.speechRate).coerceIn(0.72f, 1.55f)
            volume = seg.mood.volume
        } else {
            val narratorMale = characterCast["Narrator"]!!.copy(preferredRegion = prefs.narratorAccent)
            pickVoiceFor(narratorMale)?.let { v -> runCatching { engine.voice = v } }
            effectivePitch = 0.96f
            effectiveRate = prefs.speechRate.coerceIn(0.75f, 1.45f)
            volume = 0.95f
        }

        engine.setPitch(effectivePitch)
        engine.setSpeechRate(effectiveRate)

        val params = Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, volume)
        }

        _playback.value = _playback.value.copy(
            isPlaying = true,
            isPaused = false,
            currentSpeaker = seg.speaker,
            currentMood = seg.mood,
            activeParagraphIndex = seg.paragraphIndex,
            totalParagraphs = currentParagraphs.size,
            sceneId = currentSceneId,
        )

        engine.speak(seg.text, TextToSpeech.QUEUE_FLUSH, params, "$generation:seg:$index")
    }

    private fun parseSceneIntoSegments(paragraphs: List<String>): List<SpeechSegment> {
        val out = ArrayList<SpeechSegment>()
        var lastDialogueSpeaker = "Barry"
        var recentMentionedSpeaker: String? = null

        val quoteRegex = Regex("[\"“]([^\"”]+)[\"”]")

        paragraphs.forEachIndexed { pIdx, rawPara ->
            val para = rawPara.trim()
            if (para.isEmpty()) return@forEachIndexed

            val paraMood = detectSituationMood(para, defaultMood = SituationMood.CALM)
            val matches = quoteRegex.findAll(para).toList()

            if (matches.isEmpty()) {
                findMentionedCharacter(para)?.let { recentMentionedSpeaker = it }
                out.add(
                    SpeechSegment(
                        paragraphIndex = pIdx,
                        speaker = "Narrator",
                        isDialogue = false,
                        mood = paraMood,
                        text = para,
                        pauseAfterMs = 240L,
                    ),
                )
                return@forEachIndexed
            }

            var cursor = 0
            for ((mIdx, m) in matches.withIndex()) {
                val before = para.substring(cursor, m.range.first).trim()
                val afterEnd = matches.getOrNull(mIdx + 1)?.range?.first ?: para.length
                val after = para.substring(m.range.last + 1, afterEnd).trim()
                val spokenText = m.groupValues[1].trim()

                if (before.isNotEmpty()) {
                    findMentionedCharacter(before)?.let { recentMentionedSpeaker = it }
                    out.add(
                        SpeechSegment(
                            paragraphIndex = pIdx,
                            speaker = "Narrator",
                            isDialogue = false,
                            mood = detectSituationMood(before, paraMood),
                            text = before,
                            pauseAfterMs = 110L,
                        ),
                    )
                }

                if (spokenText.isNotEmpty()) {
                    val speaker = inferSpeaker(
                        beforeText = before,
                        afterText = after,
                        quotedText = spokenText,
                        recentMentioned = recentMentionedSpeaker,
                        lastDialogueSpeaker = lastDialogueSpeaker,
                    )
                    lastDialogueSpeaker = speaker
                    recentMentionedSpeaker = speaker

                    val profileDefault = characterCast[speaker]?.defaultMood ?: SituationMood.CALM
                    val dialogueMood = detectSituationMood(
                        text = "$spokenText $after $before",
                        defaultMood = if (paraMood != SituationMood.CALM) paraMood else profileDefault,
                        spokenOnly = spokenText,
                    )

                    out.add(
                        SpeechSegment(
                            paragraphIndex = pIdx,
                            speaker = speaker,
                            isDialogue = true,
                            mood = dialogueMood,
                            text = spokenText,
                            pauseAfterMs = if (mIdx == matches.lastIndex && after.isEmpty()) 240L else 120L,
                        ),
                    )
                }

                cursor = m.range.last + 1
            }

            val tail = para.substring(cursor).trim()
            if (tail.isNotEmpty()) {
                findMentionedCharacter(tail)?.let { recentMentionedSpeaker = it }
                out.add(
                    SpeechSegment(
                        paragraphIndex = pIdx,
                        speaker = "Narrator",
                        isDialogue = false,
                        mood = detectSituationMood(tail, paraMood),
                        text = tail,
                        pauseAfterMs = 240L,
                    ),
                )
            }
        }
        return out
    }

    private fun inferSpeaker(
        beforeText: String,
        afterText: String,
        quotedText: String,
        recentMentioned: String?,
        lastDialogueSpeaker: String,
    ): String {
        detectAttributionInClause(afterText.take(90))?.let { return it }
        detectAttributionInClause(beforeText.takeLast(90))?.let { return it }
        findMentionedCharacter(afterText.take(70))?.let { return it }
        findMentionedCharacter(beforeText.takeLast(70))?.let { return it }
        val firstPersonRegex = Regex("\\b(I|me|my)\\b")
        if (firstPersonRegex.containsMatchIn(afterText.take(35)) || firstPersonRegex.containsMatchIn(beforeText.takeLast(35))) {
            return "Barry"
        }
        val addressed = findMentionedCharacter(quotedText)
        if (addressed != null && addressed == recentMentioned && addressed != "Barry") {
            return "Barry"
        }
        return recentMentioned ?: lastDialogueSpeaker
    }

    private fun detectAttributionInClause(clause: String): String? {
        if (clause.isBlank()) return null
        val lower = clause.lowercase(Locale.US)
        val hasSpeechVerb = speechVerbs.any { Regex("\\b$it\\b").containsMatchIn(lower) }
        if (!hasSpeechVerb) return null
        if (Regex("\\bi\\s+(?:${speechVerbs.joinToString("|")})\\b").containsMatchIn(lower)) {
            return "Barry"
        }
        for (name in castNamesOrdered) {
            if (Regex("\\b${Regex.escape(name)}\\b").containsMatchIn(clause)) {
                return name
            }
        }
        return null
    }

    private fun findMentionedCharacter(text: String): String? {
        if (text.isBlank()) return null
        for (name in castNamesOrdered) {
            if (Regex("\\b${Regex.escape(name)}\\b").containsMatchIn(text)) {
                return name
            }
        }
        return null
    }

    private fun detectSituationMood(
        text: String,
        defaultMood: SituationMood,
        spokenOnly: String = text,
    ): SituationMood {
        val lower = text.lowercase(Locale.US)

        if (Regex("\\b(whisper|whispered|whispering|murmur|murmured|mutter|muttered|hissed|quietly|softly|under (?:his|her|my) breath|low voice)\\b").containsMatchIn(lower)) {
            return SituationMood.WHISPERING
        }
        if (Regex("\\b(shout|shouted|shouting|yell|yelled|scream|screamed|roar|roared|bellow|bellowed|cried out|watch out|look out|run!)\\b").containsMatchIn(lower) ||
            spokenOnly.contains("!!") ||
            (spokenOnly.endsWith("!") && Regex("\\b[A-Z]{3,}\\b").containsMatchIn(spokenOnly))
        ) {
            return SituationMood.SHOUTING
        }
        if (Regex("\\b(growl|growled|snarl|snarled|snapped|furiously|angrily|glared|threaten|threatened|warned|coldly|bastard|shut up|how dare|kill you)\\b").containsMatchIn(lower)) {
            return SituationMood.ANGRY
        }
        if (Regex("\\b(laugh|laughed|laughing|giggle|giggled|chuckle|chuckled|cackle|cackled|snicker|grin|grinned|smirk|smirked|teased|joked|haha|hahaha|hehe|playfully|amused)\\b").containsMatchIn(lower)) {
            return SituationMood.PLAYFUL
        }
        if (Regex("\\b(sword|blade|fireball|spell|attack|dodge|dodged|strike|struck|blood|blast|lightning|combat|fight|fighting|enemy|ambush|explosion|dagger|arrow)\\b").containsMatchIn(lower)) {
            return SituationMood.COMBAT
        }
        if (Regex("\\b(sigh|sighed|tears|crying|wept|sorry|sadly|mourn|grief|dead|died|death|regret|alone|heavily|apologize|forgive)\\b").containsMatchIn(lower) ||
            spokenOnly.contains("...")
        ) {
            return SituationMood.SOMBER
        }
        if (Regex("\\b(eerie|chilling|ominous|shadow|darkness|ethereal|prophecy|ancient|timeweaver|banshee|stillwater|lessathi|magium)\\b").containsMatchIn(lower)) {
            return SituationMood.EERIE
        }
        if (spokenOnly.endsWith("!")) {
            return SituationMood.SHOUTING
        }
        if (spokenOnly.endsWith("?") || Regex("\\b(asked|wondered|confused|curiously)\\b").containsMatchIn(lower)) {
            return SituationMood.QUESTIONING
        }
        return defaultMood
    }

    fun shutdown() {
        activeGeneration++
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
    }
}
