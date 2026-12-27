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
    val enabled: Boolean = true,               // Show floating TTS bubble next to dock (EN & AR)
    val speechRate: Float = 1.0f,              // 0.70f .. 1.50f
    val narratorPitch: Float = 0.95f,          // 0.80f .. 1.15f
    val readingStyle: String = "storyteller",  // "storyteller" | "dramatic" | "calm" | "energetic"
    val paragraphPauseMs: Long = 320L,         // 150L | 320L | 550L
    val expressiveVoices: Boolean = true,      // Character voices + situation mood tones
    val arabicPhoneticNames: Boolean = true,   // Pronounce English names in fluent Arabic phonetics
    val readChoicesAloud: Boolean = false,     // Also narrate available choices after story text
    val autoReadScenes: Boolean = false,       // Auto-start speaking on new scene
    val preferNeuralOnline: Boolean = true,    // Prefer studio HD Neural (-network) models when online
    val narratorAccent: String = "US",         // English Male accent: "US" | "GB" | "AU"
    val arabicNarratorVoiceId: String = "auto",// "auto" (best male HD) or specific Android Voice.name
    val sleepTimerMinutes: Int = 0,            // 0 = Off, 10, 20, 30
)

object MagiumTtsPrefs {
    private const val PREF_NAME = "magium_tts_exp_prefs"
    private const val KEY_ENABLED = "tts_enabled"
    private const val KEY_RATE = "tts_rate"
    private const val KEY_PITCH = "tts_narrator_pitch"
    private const val KEY_STYLE = "tts_reading_style"
    private const val KEY_PAUSE = "tts_para_pause_ms"
    private const val KEY_EXPRESSIVE = "tts_expressive"
    private const val KEY_AR_PHONETIC = "tts_ar_phonetic_names"
    private const val KEY_READ_CHOICES = "tts_read_choices"
    private const val KEY_AUTO_READ = "tts_auto_read"
    private const val KEY_PREFER_NEURAL = "tts_prefer_neural"
    private const val KEY_NARRATOR_ACCENT = "tts_narrator_accent"
    private const val KEY_AR_VOICE_ID = "tts_ar_narrator_voice_id"
    private const val KEY_SLEEP_MIN = "tts_sleep_timer_min"

    private val _state = MutableStateFlow(TtsPrefs())
    val state: StateFlow<TtsPrefs> = _state.asStateFlow()
    private var loaded = false

    fun ensureLoaded(context: Context) {
        if (loaded) return
        loaded = true
        val sp = context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        _state.value = TtsPrefs(
            enabled = sp.getBoolean(KEY_ENABLED, true),
            speechRate = sp.getFloat(KEY_RATE, 1.0f).coerceIn(0.70f, 1.50f),
            narratorPitch = sp.getFloat(KEY_PITCH, 0.95f).coerceIn(0.80f, 1.15f),
            readingStyle = sp.getString(KEY_STYLE, "storyteller") ?: "storyteller",
            paragraphPauseMs = sp.getLong(KEY_PAUSE, 320L).coerceIn(100L, 800L),
            expressiveVoices = sp.getBoolean(KEY_EXPRESSIVE, true),
            arabicPhoneticNames = sp.getBoolean(KEY_AR_PHONETIC, true),
            readChoicesAloud = sp.getBoolean(KEY_READ_CHOICES, false),
            autoReadScenes = sp.getBoolean(KEY_AUTO_READ, false),
            preferNeuralOnline = sp.getBoolean(KEY_PREFER_NEURAL, true),
            narratorAccent = sp.getString(KEY_NARRATOR_ACCENT, "US") ?: "US",
            arabicNarratorVoiceId = sp.getString(KEY_AR_VOICE_ID, "auto") ?: "auto",
            sleepTimerMinutes = sp.getInt(KEY_SLEEP_MIN, 0),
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
            .putFloat(KEY_PITCH, next.narratorPitch)
            .putString(KEY_STYLE, next.readingStyle)
            .putLong(KEY_PAUSE, next.paragraphPauseMs)
            .putBoolean(KEY_EXPRESSIVE, next.expressiveVoices)
            .putBoolean(KEY_AR_PHONETIC, next.arabicPhoneticNames)
            .putBoolean(KEY_READ_CHOICES, next.readChoicesAloud)
            .putBoolean(KEY_AUTO_READ, next.autoReadScenes)
            .putBoolean(KEY_PREFER_NEURAL, next.preferNeuralOnline)
            .putString(KEY_NARRATOR_ACCENT, next.narratorAccent)
            .putString(KEY_AR_VOICE_ID, next.arabicNarratorVoiceId)
            .putInt(KEY_SLEEP_MIN, next.sleepTimerMinutes)
            .apply()
    }
}

enum class VoiceGender { MALE, FEMALE }

data class ArabicVoiceChoiceUi(
    val id: String,          // Voice.name
    val label: String,       // Clean user-facing label e.g. "AR Male 1 · HD Neural"
    val isMale: Boolean,
    val isHdNeural: Boolean,
)

// Subtle, human-natural modulation multipliers (avoids robotic vocoder stretching!)
enum class SituationMood(
    val labelEn: String,
    val labelAr: String,
    val pitchMul: Float,
    val rateMul: Float,
    val volume: Float,
) {
    CALM("Calm", "هادئ", 1.00f, 1.00f, 0.94f),
    SHOUTING("Urgent", "عاجل", 1.05f, 1.08f, 1.00f),
    WHISPERING("Whisper", "هامس", 0.96f, 0.89f, 0.62f),
    COMBAT("Tense", "متوتر", 1.03f, 1.09f, 0.98f),
    PLAYFUL("Playful", "مرح", 1.04f, 1.04f, 0.95f),
    SOMBER("Somber", "حزين", 0.95f, 0.88f, 0.85f),
    ANGRY("Fierce", "غاضب", 0.93f, 1.04f, 1.00f),
    EERIE("Eerie", "غامض", 0.95f, 0.90f, 0.90f),
    QUESTIONING("Curious", "متسائل", 1.03f, 0.99f, 0.94f);

    fun localizedLabel(locale: String): String = if (locale == "ar") labelAr else labelEn
}

data class CharacterVoiceProfile(
    val name: String,
    val gender: VoiceGender,
    val basePitch: Float,          // Natural human timbre range (0.84..1.13)
    val baseRate: Float,
    val voiceSlot: Int,
    val preferredRegion: String = "US",
    val defaultMood: SituationMood = SituationMood.CALM,
)

data class SpeechSegment(
    val paragraphIndex: Int,       // -1 for spoken choices
    val speaker: String,
    val isDialogue: Boolean,
    val mood: SituationMood,
    val text: String,
    val lang: String,              // "en" or "ar"
    val pauseAfterMs: Long,
)

data class VoicePlaybackState(
    val isReady: Boolean = false,
    val isPlaying: Boolean = false,
    val isPaused: Boolean = false,
    val currentSpeaker: String = "Narrator",
    val currentMood: SituationMood = SituationMood.CALM,
    val currentLang: String = "en",
    val activeParagraphIndex: Int = -1,
    val totalParagraphs: Int = 0,
    val sceneId: String = "",
    val availableEnglishVoices: Int = 0,
    val hdEnglishNeuralCount: Int = 0,
    val availableArabicVoices: Int = 0,
    val hdArabicNeuralCount: Int = 0,
    val narratorVoiceLabelEn: String = "US Male · HD Neural",
    val narratorVoiceLabelAr: String = "AR Male · HD Neural",
    val arabicVoiceChoices: List<ArabicVoiceChoiceUi> = emptyList(),
    val sleepDeadlineMs: Long = 0L,
    val error: String? = null,
) {
    fun localizedSpeaker(locale: String): String = when {
        locale == "ar" && currentSpeaker == "Narrator" -> "الراوي"
        locale == "ar" && currentSpeaker == "Choices" -> "الخيارات"
        else -> currentSpeaker
    }
}

/**
 * Bilingual (Arabic & English) Character-Voice & Situational-Tone Narrator Engine.
 *
 * - Supports BOTH English ("en") and Arabic ("ar") with highest-quality HD Neural voices
 *   available on Android (automatic offline fallback if a network voice is unreachable).
 * - Always assigns a rich, natural Male voice to the Narrator (with US/UK/AU accent picker
 *   for English AND a full Arabic voice picker for every detected Arabic voice on the device).
 * - Converts English Magium character & lore names into fluent Arabic phonetics for speech
 *   so Arabic narration flows smoothly with zero robotic English-letter spelling.
 * - Supports 4 storytelling styles (Storyteller, Dramatic, Calm, Energetic), pitch/speed/pause
 *   controls, Read Choices Aloud, and Sleep Timer.
 */
class MagiumVoiceEngine(context: Context) {
    private val appContext = context.applicationContext
    private val _playback = MutableStateFlow(VoicePlaybackState())
    val playback: StateFlow<VoicePlaybackState> = _playback.asStateFlow()

    private var tts: TextToSpeech? = null
    private var isInitializing: Boolean = false
    private val pendingReadyCallbacks = ArrayList<() -> Unit>()

    // English voice pools
    private var enMaleOnline: List<Voice> = emptyList()
    private var enFemaleOnline: List<Voice> = emptyList()
    private var enMaleLocal: List<Voice> = emptyList()
    private var enFemaleLocal: List<Voice> = emptyList()
    private var allEnVoices: List<Voice> = emptyList()

    // Arabic voice pools
    private var arMaleOnline: List<Voice> = emptyList()
    private var arFemaleOnline: List<Voice> = emptyList()
    private var arMaleLocal: List<Voice> = emptyList()
    private var arFemaleLocal: List<Voice> = emptyList()
    private var allArVoices: List<Voice> = emptyList()
    private var arVoiceById: Map<String, Voice> = emptyMap()

    private var networkFallbackActive: Boolean = false
    private var currentSegments: List<SpeechSegment> = emptyList()
    private var currentIndex: Int = 0
    private var currentParagraphs: List<String> = emptyList()
    private var currentSceneId: String = ""
    private var activeGeneration: Long = 0L

    private val characterCast: Map<String, CharacterVoiceProfile> = listOf(
        CharacterVoiceProfile("Narrator", VoiceGender.MALE, 0.96f, 0.99f, 0, "US"),
        CharacterVoiceProfile("Choices", VoiceGender.MALE, 0.97f, 0.98f, 0, "US"),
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
        .filter { it != "Narrator" && it != "Choices" }
        .sortedByDescending { it.length }

    // Fluent Arabic phonetic pronunciation map for English character & lore names (speech only!)
    private val arabicPhoneticMap: List<Pair<Regex, String>> = listOf(
        "Cutthroat Dave" to "كاثروت ديف",
        "Billy Bob" to "بيلي بوب",
        "Golden Fox" to "الثعلب الذهبي",
        "Barry" to "باري",
        "Daren" to "دارين",
        "Kate" to "كيت",
        "Rose" to "روز",
        "Flower" to "فلاور",
        "Illuna" to "إيلونا",
        "Arraka" to "أراكا",
        "Hadrik" to "هادريك",
        "Eiden" to "إيدين",
        "Melindra" to "ميليندرا",
        "Leila" to "ليلى",
        "Diane" to "ديان",
        "Meridith" to "ميريديث",
        "Eleya" to "إيليا",
        "Ella" to "إيلا",
        "Tyrath" to "تايراث",
        "Selkram" to "سيلكرام",
        "Ulruk" to "أولروك",
        "Memphir" to "ميمفير",
        "Azarius" to "أزاريوس",
        "Talmak" to "تالماك",
        "Fyron" to "فايرون",
        "Golmyck" to "غولميك",
        "Kelrim" to "كيلريم",
        "Gontrok" to "غونتروك",
        "Velgos" to "فيلغوس",
        "Wilhelm" to "فيلهلم",
        "Nolderan" to "نولديران",
        "Albert" to "ألبرت",
        "Bruce" to "بروس",
        "Leo" to "ليو",
        "Henry" to "هنري",
        "Zack" to "زاك",
        "Magium" to "ماجيوم",
        "Varathia" to "فاراثيا",
        "Lessathi" to "ليساثي",
        "Stillwater" to "ستيلووتر",
        "Thilias" to "ثيلياس",
        "Ollendor" to "أوليندور",
        "Galamir" to "غالامير",
        "Banshee" to "بانشي",
        "Heksol" to "هيكسول",
    ).map { (en, ar) ->
        Regex("\"?\\b${Regex.escape(en)}\\b\"?", RegexOption.IGNORE_CASE) to ar
    }

    private val enSpeechVerbs = setOf(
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

    private val arSpeechVerbs = listOf(
        "قال", "قالت", "يقول", "تقول", "قلت", "أقول",
        "سأل", "سألت", "يسأل", "تسأل", "أسأل",
        "أجاب", "أجابت", "أجبت", "رد", "ردت", "رددت",
        "صرخ", "صرخت", "صاح", "صاحت", "هتف", "هتفت",
        "همس", "همست", "تمتم", "تمتمت", "تذمر", "تذمرت",
        "ضحك", "ضحكت", "قهقه", "قهقهت", "ابتسم", "ابتسمت",
        "تنهد", "تنهدت", "حذر", "حذرت", "زأر", "زأرت",
        "أضاف", "أضافت", "قاطع", "قاطعت", "تابع", "تابعت",
        "توسل", "توسلت", "سخر", "سخرت", "هسهس", "هسهست",
    )

    private val arFirstPersonVerbs = listOf("قلت", "أقول", "سألتُ", "أجبت", "رددت", "صرختُ", "همستُ", "تمتمتُ", "أضفت")

    private val enMalePriority = listOf(
        "iom", "gbd", "tpd", "iol", "gbb", "rjs", "afb", "afd", "end", "ene",
        "male", "guy", "andrew", "ryan", "christopher", "brian", "daniel", "arthur", "william",
    )
    private val enFemalePriority = listOf(
        "tpf", "gba", "iob", "tpc", "gbc", "gbg", "afa", "afc", "ena", "enc",
        "female", "aria", "jenny", "sonia", "natasha", "sfg",
    )
    // Official Google Speech Services Arabic (ar-XA) voice IDs + common OEM Arabic male/female names:
    // Google ar-XA: arb (Male), arc (Male), are (Male on Android Google TTS), ard (Female/Deep), ara (Female), arz (Female)
    private val arMalePriority = listOf(
        "arc", "arb", "are", "ard", "male", "hamed", "shakir", "tarik", "maged", "naayf", "bassel", "hamdan", "omar", "jamal",
    )
    private val arFemalePriority = listOf(
        "ara", "arz", "arf", "arg", "female", "zariyah", "salma", "fatima", "amany", "leila", "rana", "laila", "mariam",
    )
    private val legacyRoboticTokens = listOf("sfg", "espeak", "pico")

    init {
        MagiumTtsPrefs.ensureLoaded(appContext)
        // BATTERY OPTIMIZATION: Do NOT bind Android TextToSpeech service at app startup!
        // Google Speech Services stays completely unloaded (0% RAM/CPU/IPC) until the user
        // actually taps Play or opens Voice Settings.
    }

    /** Lazily binds Android TextToSpeech only when actually needed. */
    fun ensureInitialized(onReady: (() -> Unit)? = null) {
        if (tts != null && _playback.value.isReady) {
            onReady?.invoke()
            return
        }
        if (onReady != null) {
            synchronized(pendingReadyCallbacks) {
                pendingReadyCallbacks.add(onReady)
            }
        }
        if (isInitializing) return
        isInitializing = true
        initTts()
    }

    /** Unbinds TextToSpeech when app goes to background and isn't actively playing -> 0% idle drain! */
    fun releaseIfIdle() {
        val st = _playback.value
        if (!st.isPlaying) {
            activeGeneration++
            isInitializing = false
            synchronized(pendingReadyCallbacks) { pendingReadyCallbacks.clear() }
            runCatching {
                tts?.stop()
                tts?.shutdown()
            }
            tts = null
            _playback.value = st.copy(
                isReady = false,
                isPaused = false,
                activeParagraphIndex = -1,
            )
        }
    }

    private fun initTts() {
        runCatching {
            tts = TextToSpeech(appContext) { status ->
                isInitializing = false
                if (status == TextToSpeech.SUCCESS) {
                    val engine = tts ?: return@TextToSpeech
                    engine.language = Locale.US
                    discoverAllVoices(engine)
                    engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {}
                        override fun onDone(utteranceId: String?) {
                            val parts = utteranceId?.split(":") ?: return
                            val gen = parts.getOrNull(0)?.toLongOrNull() ?: return
                            val kind = parts.getOrNull(1) ?: return
                            if (gen != activeGeneration) return
                            if (kind == "seg") {
                                val segIdx = parts.getOrNull(2)?.toIntOrNull() ?: return
                                // Check Sleep Timer expiration cleanly between segments!
                                val deadline = _playback.value.sleepDeadlineMs
                                if (deadline > 0L && System.currentTimeMillis() >= deadline) {
                                    stop()
                                    return
                                }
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
                        override fun onError(utteranceId: String?) = handleUtteranceError(utteranceId)

                        override fun onError(utteranceId: String?, errorCode: Int) = handleUtteranceError(utteranceId)
                    })
                    publishVoiceStats()
                    val callbacks = synchronized(pendingReadyCallbacks) {
                        val copy = pendingReadyCallbacks.toList()
                        pendingReadyCallbacks.clear()
                        copy
                    }
                    callbacks.forEach { runCatching { it() } }
                } else {
                    synchronized(pendingReadyCallbacks) { pendingReadyCallbacks.clear() }
                    _playback.value = _playback.value.copy(
                        isReady = false,
                        error = "Text-to-Speech engine unavailable on this device",
                    )
                }
            }
        }.onFailure { err ->
            isInitializing = false
            synchronized(pendingReadyCallbacks) { pendingReadyCallbacks.clear() }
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
        var score = v.quality
        if (lower.contains("network") || lower.contains("neural") || lower.contains("wavenet")) score += 160
        if (legacyRoboticTokens.any { lower.contains(it) }) score -= 250
        val idx = priorityTokens.indexOfFirst { lower.contains(it) }
        if (idx >= 0) score += (40 - idx).coerceAtLeast(5)
        score -= (v.latency / 100)
        return score
    }

    private fun discoverAllVoices(engine: TextToSpeech) {
        val raw = runCatching { engine.voices.orEmpty() }.getOrDefault(emptySet())
        val usable = raw.filter { v -> v.features?.contains("notInstalled") != true }

        // --- 1. English pools ---
        val en = usable.filter { it.locale?.language.equals("en", ignoreCase = true) }
        allEnVoices = en
        val eMO = ArrayList<Voice>(); val eFO = ArrayList<Voice>()
        val eML = ArrayList<Voice>(); val eFL = ArrayList<Voice>()
        for (v in en) {
            val lower = v.name.lowercase(Locale.US)
            val feats = v.features.orEmpty().joinToString(" ").lowercase(Locale.US)
            val isMale = enMalePriority.any { lower.contains(it) } ||
                (feats.contains("male") && !feats.contains("female"))
            val isFemale = !isMale && (enFemalePriority.any { lower.contains(it) } || feats.contains("female"))
            if (isMale) {
                if (v.isNetworkConnectionRequired) eMO.add(v) else eML.add(v)
            } else if (isFemale) {
                if (v.isNetworkConnectionRequired) eFO.add(v) else eFL.add(v)
            }
        }
        enMaleOnline = eMO.sortedByDescending { voiceNaturalnessScore(it, enMalePriority) }
        enFemaleOnline = eFO.sortedByDescending { voiceNaturalnessScore(it, enFemalePriority) }
        enMaleLocal = eML.sortedByDescending { voiceNaturalnessScore(it, enMalePriority) }
        enFemaleLocal = eFL.sortedByDescending { voiceNaturalnessScore(it, enFemalePriority) }
        if (enMaleLocal.isEmpty() && enMaleOnline.isEmpty() && en.isNotEmpty()) {
            enMaleLocal = en.sortedByDescending { it.quality }
        }
        if (enFemaleLocal.isEmpty() && enFemaleOnline.isEmpty() && en.isNotEmpty()) {
            enFemaleLocal = en.sortedByDescending { it.quality }
        }

        // --- 2. Arabic pools ---
        val ar = usable.filter { it.locale?.language.equals("ar", ignoreCase = true) }
        allArVoices = ar
        arVoiceById = ar.associateBy { it.name }
        val aMO = ArrayList<Voice>(); val aFO = ArrayList<Voice>()
        val aML = ArrayList<Voice>(); val aFL = ArrayList<Voice>()
        for (v in ar) {
            val lower = v.name.lowercase(Locale.US)
            val feats = v.features.orEmpty().joinToString(" ").lowercase(Locale.US)
            val isFemale = arFemalePriority.any { lower.contains(it) } ||
                (feats.contains("female") && !feats.contains("male"))
            val isMale = !isFemale && (arMalePriority.any { lower.contains(it) } || feats.contains("male"))
            if (isMale) {
                if (v.isNetworkConnectionRequired) aMO.add(v) else aML.add(v)
            } else if (isFemale) {
                if (v.isNetworkConnectionRequired) aFO.add(v) else aFL.add(v)
            } else {
                // Unclassified Arabic voice: keep available in both pools
                if (v.isNetworkConnectionRequired) aMO.add(v) else aML.add(v)
            }
        }
        arMaleOnline = aMO.sortedByDescending { voiceNaturalnessScore(it, arMalePriority) }
        arFemaleOnline = aFO.sortedByDescending { voiceNaturalnessScore(it, arFemalePriority) }
        arMaleLocal = aML.sortedByDescending { voiceNaturalnessScore(it, arMalePriority) }
        arFemaleLocal = aFL.sortedByDescending { voiceNaturalnessScore(it, arFemalePriority) }
        if (arMaleLocal.isEmpty() && arMaleOnline.isEmpty() && ar.isNotEmpty()) {
            arMaleLocal = ar.sortedByDescending { it.quality }
        }
        if (arFemaleLocal.isEmpty() && arFemaleOnline.isEmpty() && ar.isNotEmpty()) {
            arFemaleLocal = ar.sortedByDescending { it.quality }
        }
    }

    private fun buildArabicVoiceChoicesUi(): List<ArabicVoiceChoiceUi> {
        val ranked = allArVoices.sortedWith(
            compareByDescending<Voice> { isHighQualityNeural(it) }
                .thenByDescending { it.isNetworkConnectionRequired }
                .thenByDescending { voiceNaturalnessScore(it, arMalePriority) },
        )
        var maleNum = 0
        var femaleNum = 0
        return ranked.map { v ->
            val lower = v.name.lowercase(Locale.US)
            val isFemale = arFemalePriority.any { lower.contains(it) }
            val isMale = !isFemale
            val hd = isHighQualityNeural(v)
            val tag = when {
                lower.contains("-arc") -> "C"
                lower.contains("-arb") -> "B"
                lower.contains("-are") -> "E"
                lower.contains("-ard") -> "D"
                lower.contains("-ara") -> "A"
                lower.contains("-arz") -> "Z"
                else -> ""
            }
            val tier = when {
                v.isNetworkConnectionRequired && hd -> "HD"
                hd -> "Neural"
                else -> "Local"
            }
            val label = if (isMale) {
                maleNum++
                val code = if (tag.isNotEmpty()) " $tag" else " $maleNum"
                "ذكر$code · $tier"
            } else {
                femaleNum++
                val code = if (tag.isNotEmpty()) " $tag" else " $femaleNum"
                "أنثى$code · $tier"
            }
            ArabicVoiceChoiceUi(
                id = v.name,
                label = label,
                isMale = isMale,
                isHdNeural = hd,
            )
        }
    }

    private fun publishVoiceStats() {
        val prefs = MagiumTtsPrefs.state.value
        val enNarrator = pickVoiceFor(
            characterCast["Narrator"]!!.copy(preferredRegion = prefs.narratorAccent),
            lang = "en",
        )
        val arNarrator = pickVoiceFor(characterCast["Narrator"]!!, lang = "ar")
        _playback.value = _playback.value.copy(
            isReady = true,
            availableEnglishVoices = allEnVoices.size,
            hdEnglishNeuralCount = allEnVoices.count { isHighQualityNeural(it) },
            availableArabicVoices = allArVoices.size,
            hdArabicNeuralCount = allArVoices.count { isHighQualityNeural(it) },
            narratorVoiceLabelEn = formatVoiceLabel(enNarrator, isArabic = false),
            narratorVoiceLabelAr = formatVoiceLabel(arNarrator, isArabic = true),
            arabicVoiceChoices = buildArabicVoiceChoicesUi(),
            error = null,
        )
    }

    private fun pickVoiceFor(profile: CharacterVoiceProfile, lang: String): Voice? {
        val prefs = MagiumTtsPrefs.state.value
        val useOnline = prefs.preferNeuralOnline && !networkFallbackActive

        if (lang == "ar") {
            // Respect user's explicit Arabic Narrator voice choice if selected!
            if ((profile.name == "Narrator" || profile.name == "Choices") && prefs.arabicNarratorVoiceId != "auto") {
                val explicit = arVoiceById[prefs.arabicNarratorVoiceId]
                if (explicit != null && (!explicit.isNetworkConnectionRequired || !networkFallbackActive)) {
                    return explicit
                }
            }
            val primaryPool = when (profile.gender) {
                VoiceGender.MALE -> if (useOnline) {
                    (arMaleOnline + arMaleLocal).ifEmpty { allArVoices }
                } else {
                    (arMaleLocal + arMaleOnline).ifEmpty { allArVoices }
                }
                VoiceGender.FEMALE -> if (useOnline) {
                    (arFemaleOnline + arFemaleLocal).ifEmpty { allArVoices }
                } else {
                    (arFemaleLocal + arFemaleOnline).ifEmpty { allArVoices }
                }
            }
            if (primaryPool.isEmpty()) return null
            val hdOnly = primaryPool.filter { isHighQualityNeural(it) }
            val qualityPool = if (hdOnly.isNotEmpty()) hdOnly else primaryPool
            return qualityPool[profile.voiceSlot % qualityPool.size]
        }

        // English selection
        val primaryPool = when (profile.gender) {
            VoiceGender.MALE -> if (useOnline) {
                (enMaleOnline + enMaleLocal).ifEmpty { allEnVoices }
            } else {
                (enMaleLocal + enMaleOnline).ifEmpty { allEnVoices }
            }
            VoiceGender.FEMALE -> if (useOnline) {
                (enFemaleOnline + enFemaleLocal).ifEmpty { allEnVoices }
            } else {
                (enFemaleLocal + enFemaleOnline).ifEmpty { allEnVoices }
            }
        }
        if (primaryPool.isEmpty()) return null
        val hdOnly = primaryPool.filter { isHighQualityNeural(it) }
        val qualityPool = if (hdOnly.isNotEmpty()) hdOnly else primaryPool
        val regional = qualityPool.filter { it.locale?.country.equals(profile.preferredRegion, ignoreCase = true) }
        val chosenPool = if (regional.isNotEmpty()) regional else qualityPool
        return chosenPool[profile.voiceSlot % chosenPool.size]
    }

    private fun formatVoiceLabel(voice: Voice?, isArabic: Boolean): String {
        if (voice == null) return if (isArabic) "صوت عربي (الراوي)" else "Male Voice"
        val tier = when {
            voice.isNetworkConnectionRequired && isHighQualityNeural(voice) -> "HD Neural"
            isHighQualityNeural(voice) -> "Local Neural"
            else -> "Standard"
        }
        if (isArabic) {
            return "عربي · $tier"
        }
        val region = when (voice.locale?.country?.uppercase(Locale.US)) {
            "GB" -> "UK"
            "AU" -> "AU"
            "IN" -> "IN"
            else -> "US"
        }
        return "$region Male · $tier"
    }

    fun refreshVoicePrefs() {
        networkFallbackActive = false
        publishVoiceStats()
    }

    fun togglePlayPause(sceneId: String, paragraphs: List<String>, choices: List<String>, lang: String) {
        val st = _playback.value
        if (st.isPlaying && currentSceneId == sceneId && st.currentLang == lang) {
            pause()
        } else if (st.isPaused && currentSceneId == sceneId && st.currentLang == lang && currentSegments.isNotEmpty()) {
            ensureInitialized { resume() }
        } else {
            networkFallbackActive = false
            ensureInitialized {
                speakScene(sceneId, paragraphs, choices, lang, startParagraph = 0)
            }
        }
    }

    fun speakScene(
        sceneId: String,
        paragraphs: List<String>,
        choices: List<String> = emptyList(),
        lang: String = "en",
        startParagraph: Int = 0,
    ) {
        if (paragraphs.isEmpty()) return
        if (!_playback.value.isReady || tts == null) {
            ensureInitialized { speakScene(sceneId, paragraphs, choices, lang, startParagraph) }
            return
        }
        val prefs = MagiumTtsPrefs.state.value
        currentSceneId = sceneId
        currentParagraphs = paragraphs
        currentSegments = parseSceneIntoSegments(paragraphs, choices, lang, prefs)
        if (currentSegments.isEmpty()) {
            stop()
            return
        }
        val firstSegIdx = currentSegments.indexOfFirst { it.paragraphIndex >= startParagraph }
            .takeIf { it >= 0 } ?: 0
        currentIndex = firstSegIdx
        activeGeneration++

        val deadline = if (prefs.sleepTimerMinutes > 0) {
            System.currentTimeMillis() + prefs.sleepTimerMinutes * 60_000L
        } else {
            0L
        }
        _playback.value = _playback.value.copy(
            currentLang = lang,
            sleepDeadlineMs = deadline,
        )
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
            sleepDeadlineMs = 0L,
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

    fun previewCharacterSample(lang: String) {
        networkFallbackActive = false
        ensureInitialized {
            val sample = if (lang == "ar") {
                listOf(
                    "هبّ نسيم بارد في أرجاء الغابة مع بداية بطولة السحرة في فاراثيا.",
                    "\"احذر يا \"Barry\"!\" صرخ \"Daren\" وهو يرفع سيفه المسحور في وجه كرة النار.",
                    "\"لا تقلق يا \"Daren\"،\" همست \"Rose\" بابتسامة دافئة ولطيفة. \"كل شيء سيكون على ما يرام.\"",
                    "\"هاهاها! يا إلهي، هذا سيكون ممتعاً للغاية!\" قهقهت \"Arraka\" من داخل التميمة.",
                )
            } else {
                listOf(
                    "A cool breeze swept across the forest clearing as the tournament began.",
                    "\"Watch out, Barry!\" Daren shouted, raising his enchanted blade against the incoming blast of fire.",
                    "\"Don't worry, Daren,\" Rose said softly with a gentle smile. \"Everything is going to be alright.\"",
                    "\"Hahaha! Oh, this is going to be fun!\" Arraka cackled from inside the amulet.",
                )
            }
            speakScene("__voice_preview__", sample, emptyList(), lang, startParagraph = 0)
        }
    }

    fun previewSpecificArabicVoice(voiceId: String) {
        if (!_playback.value.isReady || tts == null) {
            ensureInitialized { previewSpecificArabicVoice(voiceId) }
            return
        }
        val engine = tts ?: return
        networkFallbackActive = false
        activeGeneration++
        val gen = activeGeneration
        val prefs = MagiumTtsPrefs.state.value
        val v = if (voiceId == "auto") {
            pickVoiceFor(characterCast["Narrator"]!!, lang = "ar")
        } else {
            arVoiceById[voiceId] ?: pickVoiceFor(characterCast["Narrator"]!!, lang = "ar")
        }
        if (v != null) {
            runCatching { engine.voice = v }
        } else {
            runCatching { engine.language = Locale("ar") }
        }
        val (stylePitch, styleRate, _) = styleMultipliers(prefs.readingStyle)
        engine.setPitch((prefs.narratorPitch * stylePitch).coerceIn(0.80f, 1.18f))
        engine.setSpeechRate((prefs.speechRate * styleRate).coerceIn(0.70f, 1.50f))
        currentSegments = listOf(
            SpeechSegment(
                paragraphIndex = -1,
                speaker = "Narrator",
                isDialogue = false,
                mood = SituationMood.CALM,
                text = "مرحباً بك في عالم ماجيوم. هكذا سيقرأ الراوي القصة بهذا الصوت.",
                lang = "ar",
                pauseAfterMs = 0L,
            ),
        )
        currentIndex = 0
        currentSceneId = "__voice_preview__"
        _playback.value = _playback.value.copy(
            isPlaying = true,
            isPaused = false,
            currentSpeaker = "Narrator",
            currentMood = SituationMood.CALM,
            currentLang = "ar",
            activeParagraphIndex = -1,
            sceneId = "__voice_preview__",
        )
        val params = Bundle().apply { putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 0.96f) }
        engine.speak(currentSegments[0].text, TextToSpeech.QUEUE_FLUSH, params, "$gen:seg:0")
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

    // Returns (pitchMul, rateMul, moodIntensity) for the selected reading style
    private fun styleMultipliers(style: String): Triple<Float, Float, Float> = when (style) {
        "dramatic" -> Triple(0.96f, 0.94f, 1.35f)
        "calm" -> Triple(0.98f, 0.88f, 0.65f)
        "energetic" -> Triple(1.03f, 1.09f, 1.10f)
        else -> Triple(1.00f, 0.98f, 1.00f) // "storyteller"
    }

    private fun blendMultiplier(rawMul: Float, intensity: Float): Float {
        return 1.0f + (rawMul - 1.0f) * intensity
    }

    private fun speakSegment(index: Int, generation: Long) {
        val engine = tts ?: return
        val seg = currentSegments.getOrNull(index) ?: return
        val prefs = MagiumTtsPrefs.state.value
        val baseProfile = characterCast[seg.speaker] ?: characterCast["Narrator"]!!
        val profile = if (seg.speaker == "Narrator" || seg.speaker == "Choices") {
            baseProfile.copy(
                basePitch = prefs.narratorPitch,
                preferredRegion = prefs.narratorAccent,
            )
        } else {
            baseProfile
        }

        val (stylePitch, styleRate, moodIntensity) = styleMultipliers(prefs.readingStyle)
        val effectivePitch: Float
        val effectiveRate: Float
        val volume: Float

        val chosenVoice = if (prefs.expressiveVoices) {
            pickVoiceFor(profile, seg.lang)
        } else {
            val narratorOnly = characterCast["Narrator"]!!.copy(preferredRegion = prefs.narratorAccent)
            pickVoiceFor(narratorOnly, seg.lang)
        }

        if (chosenVoice != null) {
            runCatching { engine.voice = chosenVoice }
        } else {
            runCatching {
                engine.language = if (seg.lang == "ar") Locale("ar") else Locale.US
            }
        }

        if (prefs.expressiveVoices) {
            val moodPitch = blendMultiplier(seg.mood.pitchMul, moodIntensity)
            val moodRate = blendMultiplier(seg.mood.rateMul, moodIntensity)
            // Keep character relative pitch scaled gently around user's narratorPitch preference
            val charPitch = if (seg.speaker == "Narrator" || seg.speaker == "Choices") {
                prefs.narratorPitch
            } else {
                (profile.basePitch * (prefs.narratorPitch / 0.96f))
            }
            effectivePitch = (charPitch * stylePitch * moodPitch).coerceIn(0.80f, 1.18f)
            effectiveRate = (profile.baseRate * styleRate * moodRate * prefs.speechRate).coerceIn(0.68f, 1.60f)
            volume = seg.mood.volume
        } else {
            effectivePitch = (prefs.narratorPitch * stylePitch).coerceIn(0.80f, 1.18f)
            effectiveRate = (prefs.speechRate * styleRate).coerceIn(0.68f, 1.60f)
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
            currentLang = seg.lang,
            activeParagraphIndex = seg.paragraphIndex,
            totalParagraphs = currentParagraphs.size,
            sceneId = currentSceneId,
        )

        val spokenText = if (seg.lang == "ar") {
            prepareArabicTextForSpeech(seg.text, prefs.arabicPhoneticNames)
        } else {
            seg.text
        }

        engine.speak(spokenText, TextToSpeech.QUEUE_FLUSH, params, "$generation:seg:$index")
    }

    /**
     * Cleans BiDi control characters and converts English Magium character/lore names
     * into fluent Arabic phonetic spellings for natural Arabic TTS pronunciation.
     */
    private fun prepareArabicTextForSpeech(raw: String, phoneticNames: Boolean): String {
        var s = raw
            .replace("\u200F", "")
            .replace("\u200E", "")
            .replace("\u2066", "")
            .replace("\u2067", "")
            .replace("\u2069", "")
        if (phoneticNames) {
            for ((regex, arabicPhonetic) in arabicPhoneticMap) {
                if (regex.containsMatchIn(s)) {
                    s = regex.replace(s, arabicPhonetic)
                }
            }
            // Join spaced Arabic clitic prepositions cleanly (e.g. "لـ باري" -> "لِباري")
            s = s
                .replace(Regex("لـ\\s+"), "لِ")
                .replace(Regex("بـ\\s+"), "بِ")
                .replace(Regex("كـ\\s+"), "كَ")
        }
        return s.replace("«", "").replace("»", "").replace("\"", "").replace("“", "").replace("”", "").trim()
    }

    private fun parseSceneIntoSegments(
        paragraphs: List<String>,
        choices: List<String>,
        lang: String,
        prefs: TtsPrefs,
    ): List<SpeechSegment> {
        val out = ArrayList<SpeechSegment>()
        var lastDialogueSpeaker = "Barry"
        var recentMentionedSpeaker: String? = null
        val isArabic = lang == "ar"
        val paraPause = prefs.paragraphPauseMs
        val midPause = (paraPause * 0.42f).toLong().coerceIn(80L, 220L)

        // Match dialogue quotes ("" / “” / «») cleanly
        val quoteRegex = Regex("[\"“«]([^\"”»]+)[\"”»]")
        val isolatedNameQuoteRegex = Regex("\\u2066\"([^\"]+)\"\\u2069")

        paragraphs.forEachIndexed { pIdx, rawPara ->
            // Unwrap BiDi-isolated English name quotes (\u2066"Barry"\u2069 -> Barry) BEFORE dialogue parsing
            // so names spoken INSIDE Arabic dialogue ("احذر يا "Barry"!") never break the outer dialogue quotes!
            val unwrapped = if (isArabic) {
                isolatedNameQuoteRegex.replace(rawPara) { it.groupValues[1] }
            } else {
                rawPara
            }
            val para = unwrapped
                .replace("\u200F", "")
                .replace("\u2066", "")
                .replace("\u2069", "")
                .trim()
            if (para.isEmpty()) return@forEachIndexed

            val paraMood = detectSituationMood(para, isArabic, defaultMood = SituationMood.CALM)
            val allQuotes = quoteRegex.findAll(para).toList()
            // In Arabic, character names themselves are wrapped in "" (e.g. "Rose", "Cutthroat Dave").
            // Filter out standalone protected names so ONLY actual spoken dialogue lines count as dialogue!
            val dialogueMatches = if (isArabic) {
                allQuotes.filter { m ->
                    val inside = m.groupValues[1].trim()
                    val isJustName = castNamesOrdered.any { it.equals(inside, ignoreCase = true) } ||
                        inside.equals("Magium", true) || inside.equals("Varathia", true) ||
                        inside.equals("Lessathi", true) || inside.equals("Stillwater", true) ||
                        inside.equals("Thilias", true) || inside.equals("Ollendor", true) ||
                        inside.equals("Galamir", true) || inside.equals("Banshee", true) ||
                        inside.equals("Heksol", true)
                    !isJustName && inside.length >= 2
                }
            } else {
                allQuotes
            }

            if (dialogueMatches.isEmpty()) {
                findMentionedCharacter(para)?.let { recentMentionedSpeaker = it }
                out.add(
                    SpeechSegment(
                        paragraphIndex = pIdx,
                        speaker = "Narrator",
                        isDialogue = false,
                        mood = paraMood,
                        text = para,
                        lang = lang,
                        pauseAfterMs = paraPause,
                    ),
                )
                return@forEachIndexed
            }

            var cursor = 0
            for ((mIdx, m) in dialogueMatches.withIndex()) {
                val before = para.substring(cursor, m.range.first).trim()
                val afterEnd = dialogueMatches.getOrNull(mIdx + 1)?.range?.first ?: para.length
                val after = para.substring(m.range.last + 1, afterEnd).trim()
                val spokenText = m.groupValues[1].trim()

                if (before.isNotEmpty()) {
                    findMentionedCharacter(before)?.let { recentMentionedSpeaker = it }
                    out.add(
                        SpeechSegment(
                            paragraphIndex = pIdx,
                            speaker = "Narrator",
                            isDialogue = false,
                            mood = detectSituationMood(before, isArabic, paraMood),
                            text = before,
                            lang = lang,
                            pauseAfterMs = midPause,
                        ),
                    )
                }

                if (spokenText.isNotEmpty()) {
                    val speaker = inferSpeaker(
                        beforeText = before,
                        afterText = after,
                        quotedText = spokenText,
                        isArabic = isArabic,
                        recentMentioned = recentMentionedSpeaker,
                        lastDialogueSpeaker = lastDialogueSpeaker,
                    )
                    lastDialogueSpeaker = speaker
                    recentMentionedSpeaker = speaker

                    val profileDefault = characterCast[speaker]?.defaultMood ?: SituationMood.CALM
                    val dialogueMood = detectSituationMood(
                        text = "$spokenText $after $before",
                        isArabic = isArabic,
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
                            lang = lang,
                            pauseAfterMs = if (mIdx == dialogueMatches.lastIndex && after.isEmpty()) paraPause else midPause,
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
                        mood = detectSituationMood(tail, isArabic, paraMood),
                        text = tail,
                        lang = lang,
                        pauseAfterMs = paraPause,
                    ),
                )
            }
        }

        // Optional: Read Choices Aloud after the scene's story paragraphs finish!
        if (prefs.readChoicesAloud && choices.isNotEmpty()) {
            choices.forEachIndexed { cIdx, chText ->
                val clean = chText.trim()
                if (clean.isNotEmpty()) {
                    val prefix = if (isArabic) "الخيار ${cIdx + 1}: " else "Choice ${cIdx + 1}: "
                    out.add(
                        SpeechSegment(
                            paragraphIndex = -1,
                            speaker = "Choices",
                            isDialogue = false,
                            mood = SituationMood.CALM,
                            text = "$prefix$clean",
                            lang = lang,
                            pauseAfterMs = paraPause,
                        ),
                    )
                }
            }
        }
        return out
    }

    private fun inferSpeaker(
        beforeText: String,
        afterText: String,
        quotedText: String,
        isArabic: Boolean,
        recentMentioned: String?,
        lastDialogueSpeaker: String,
    ): String {
        detectAttributionInClause(afterText.take(100), isArabic)?.let { return it }
        detectAttributionInClause(beforeText.takeLast(100), isArabic)?.let { return it }
        findMentionedCharacter(afterText.take(80))?.let { return it }
        findMentionedCharacter(beforeText.takeLast(80))?.let { return it }

        if (!isArabic) {
            val firstPersonRegex = Regex("\\b(I|me|my)\\b")
            if (firstPersonRegex.containsMatchIn(afterText.take(35)) || firstPersonRegex.containsMatchIn(beforeText.takeLast(35))) {
                return "Barry"
            }
        } else {
            if (arFirstPersonVerbs.any { afterText.take(40).contains(it) || beforeText.takeLast(40).contains(it) }) {
                return "Barry"
            }
        }

        val addressed = findMentionedCharacter(quotedText)
        if (addressed != null && addressed == recentMentioned && addressed != "Barry") {
            return "Barry"
        }
        return recentMentioned ?: lastDialogueSpeaker
    }

    private fun detectAttributionInClause(clause: String, isArabic: Boolean): String? {
        if (clause.isBlank()) return null
        if (isArabic) {
            val hasArVerb = arSpeechVerbs.any { clause.contains(it) }
            if (!hasArVerb) return null
            for (name in castNamesOrdered) {
                if (Regex("\\b${Regex.escape(name)}\\b", RegexOption.IGNORE_CASE).containsMatchIn(clause)) {
                    return name
                }
            }
            if (arFirstPersonVerbs.any { clause.contains(it) }) return "Barry"
            return null
        }

        val lower = clause.lowercase(Locale.US)
        val hasSpeechVerb = enSpeechVerbs.any { Regex("\\b$it\\b").containsMatchIn(lower) }
        if (!hasSpeechVerb) return null
        if (Regex("\\bi\\s+(?:${enSpeechVerbs.joinToString("|")})\\b").containsMatchIn(lower)) {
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
            if (Regex("\\b${Regex.escape(name)}\\b", RegexOption.IGNORE_CASE).containsMatchIn(text)) {
                return name
            }
        }
        return null
    }

    private fun detectSituationMood(
        text: String,
        isArabic: Boolean,
        defaultMood: SituationMood,
        spokenOnly: String = text,
    ): SituationMood {
        if (isArabic) {
            if (listOf("همس", "همست", "بهمس", "بصوت خافت", "بصوت منخفض", "تمتم", "تمتمت", "بهدوء", "بلطف", "تحت أنفاس").any { text.contains(it) }) {
                return SituationMood.WHISPERING
            }
            if (listOf("صرخ", "صرخت", "صاح", "صاحت", "زأر", "هتف", "هتفت", "احذر", "انتبه", "اهرب", "توقف!").any { text.contains(it) } || spokenOnly.contains("!!")) {
                return SituationMood.SHOUTING
            }
            if (listOf("بغضب", "غاضب", "غاضبة", "حذر", "حذرت", "هدد", "هددت", "ببرود", "زمجر", "اخرس", "أحمق", "تجرؤ", "سأقتلك").any { text.contains(it) }) {
                return SituationMood.ANGRY
            }
            if (listOf("ضحك", "ضحكت", "قهقه", "قهقهت", "ابتسم", "ابتسمت", "ساخر", "ممازح", "هاها", "ههه", "بمرح", "بابتسامة").any { text.contains(it) }) {
                return SituationMood.PLAYFUL
            }
            if (listOf("سيف", "نصل", "كرة نار", "تعويذة", "هجوم", "تفادى", "دم", "انفجار", "برق", "قتال", "معركة", "عدو", "كمين", "خنجر", "سهم").any { text.contains(it) }) {
                return SituationMood.COMBAT
            }
            if (listOf("تنهد", "تنهدت", "دموع", "بكى", "بكت", "آسف", "بحزن", "مات", "موت", "وحيد", "ندم", "سامحني").any { text.contains(it) } || spokenOnly.contains("...")) {
                return SituationMood.SOMBER
            }
            if (listOf("غامض", "مخيف", "ظلام", "ظل", "نبوءة", "قديم", "أثيري", "ماجيوم", "فاراثيا", "بانشي", "ليساثي").any { text.contains(it) }) {
                return SituationMood.EERIE
            }
            if (spokenOnly.endsWith("!")) return SituationMood.SHOUTING
            if (spokenOnly.endsWith("؟") || spokenOnly.endsWith("?") || listOf("سأل", "سألت", "تساءل", "بفضول").any { text.contains(it) }) {
                return SituationMood.QUESTIONING
            }
            return defaultMood
        }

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
        if (spokenOnly.endsWith("!")) return SituationMood.SHOUTING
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
