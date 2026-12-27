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
    val enabled: Boolean = true,              // Show floating TTS bubble next to dock (English)
    val speechRate: Float = 1.0f,             // 0.75f .. 1.45f
    val expressiveVoices: Boolean = true,     // Character voices + situation mood tones
    val autoReadScenes: Boolean = false,      // Auto-start speaking on new scene
)

object MagiumTtsPrefs {
    private const val PREF_NAME = "magium_tts_exp_prefs"
    private const val KEY_ENABLED = "tts_enabled"
    private const val KEY_RATE = "tts_rate"
    private const val KEY_EXPRESSIVE = "tts_expressive"
    private const val KEY_AUTO_READ = "tts_auto_read"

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
            .apply()
    }
}

enum class VoiceGender { MALE, FEMALE, NEUTRAL }

enum class SituationMood(
    val label: String,
    val pitchMul: Float,
    val rateMul: Float,
    val volume: Float,
) {
    CALM("Calm", 1.00f, 1.00f, 0.92f),
    SHOUTING("Urgent", 1.09f, 1.11f, 1.00f),
    WHISPERING("Whisper", 0.93f, 0.85f, 0.58f),
    COMBAT("Tense", 1.04f, 1.12f, 0.98f),
    PLAYFUL("Playful", 1.07f, 1.06f, 0.94f),
    SOMBER("Somber", 0.91f, 0.84f, 0.82f),
    ANGRY("Fierce", 0.88f, 1.06f, 1.00f),
    EERIE("Eerie", 0.92f, 0.87f, 0.88f),
    QUESTIONING("Curious", 1.05f, 0.99f, 0.92f),
}

data class CharacterVoiceProfile(
    val name: String,
    val gender: VoiceGender,
    val basePitch: Float,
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
    val error: String? = null,
)

/**
 * Experimental English Character-Voice & Situational-Tone Text-to-Speech Engine.
 *
 * Parses story paragraphs into narration & quoted dialogue segments, attributes each spoken line
 * to its Magium character, assigns distinct on-device English voices + pitch/rate profiles per
 * character, and dynamically modulates pitch, pace, and volume based on the scene's emotion
 * (shouting, whispering, combat tension, humor, grief, menace, or eerie stillness).
 */
class MagiumVoiceEngine(context: Context) {
    private val appContext = context.applicationContext
    private val _playback = MutableStateFlow(VoicePlaybackState())
    val playback: StateFlow<VoicePlaybackState> = _playback.asStateFlow()

    private var tts: TextToSpeech? = null
    private var maleVoices: List<Voice> = emptyList()
    private var femaleVoices: List<Voice> = emptyList()
    private var allEnVoices: List<Voice> = emptyList()

    private var currentSegments: List<SpeechSegment> = emptyList()
    private var currentIndex: Int = 0
    private var currentParagraphs: List<String> = emptyList()
    private var currentSceneId: String = ""
    private var activeGeneration: Long = 0L

    private val characterCast: Map<String, CharacterVoiceProfile> = listOf(
        CharacterVoiceProfile("Narrator", VoiceGender.NEUTRAL, 0.98f, 1.00f, 0, "US"),
        CharacterVoiceProfile("Barry", VoiceGender.MALE, 1.03f, 1.03f, 0, "US"),
        CharacterVoiceProfile("Daren", VoiceGender.MALE, 0.83f, 0.94f, 1, "GB"),
        CharacterVoiceProfile("Hadrik", VoiceGender.MALE, 0.72f, 0.96f, 2, "AU"),
        CharacterVoiceProfile("Eiden", VoiceGender.MALE, 0.91f, 0.88f, 3, "GB", SituationMood.EERIE),
        CharacterVoiceProfile("Kate", VoiceGender.FEMALE, 1.02f, 1.02f, 0, "US"),
        CharacterVoiceProfile("Rose", VoiceGender.FEMALE, 1.14f, 0.94f, 1, "GB"),
        CharacterVoiceProfile("Flower", VoiceGender.FEMALE, 1.36f, 1.12f, 2, "US", SituationMood.PLAYFUL),
        CharacterVoiceProfile("Illuna", VoiceGender.FEMALE, 0.87f, 0.93f, 3, "GB"),
        CharacterVoiceProfile("Arraka", VoiceGender.FEMALE, 1.24f, 1.13f, 4, "AU", SituationMood.PLAYFUL),
        CharacterVoiceProfile("Melindra", VoiceGender.FEMALE, 1.19f, 1.08f, 2, "US", SituationMood.PLAYFUL),
        CharacterVoiceProfile("Leila", VoiceGender.FEMALE, 1.12f, 0.91f, 1, "US"),
        CharacterVoiceProfile("Diane", VoiceGender.FEMALE, 1.05f, 0.98f, 0, "GB"),
        CharacterVoiceProfile("Meridith", VoiceGender.FEMALE, 0.96f, 0.94f, 3, "GB"),
        CharacterVoiceProfile("Eleya", VoiceGender.FEMALE, 0.90f, 0.90f, 4, "GB", SituationMood.EERIE),
        CharacterVoiceProfile("Ella", VoiceGender.FEMALE, 1.28f, 1.06f, 2, "US"),
        CharacterVoiceProfile("Cutthroat Dave", VoiceGender.MALE, 0.86f, 1.12f, 4, "AU", SituationMood.ANGRY),
        CharacterVoiceProfile("Tyrath", VoiceGender.MALE, 0.62f, 0.83f, 2, "GB", SituationMood.ANGRY),
        CharacterVoiceProfile("Selkram", VoiceGender.MALE, 0.78f, 0.86f, 3, "GB", SituationMood.EERIE),
        CharacterVoiceProfile("Ulruk", VoiceGender.MALE, 0.74f, 0.92f, 2, "AU"),
        CharacterVoiceProfile("Azarius", VoiceGender.MALE, 0.80f, 0.89f, 1, "GB"),
        CharacterVoiceProfile("Talmak", VoiceGender.MALE, 0.85f, 0.95f, 4, "GB", SituationMood.ANGRY),
        CharacterVoiceProfile("Golmyck", VoiceGender.MALE, 0.82f, 0.91f, 1, "GB"),
        CharacterVoiceProfile("Kelrim", VoiceGender.MALE, 0.96f, 1.00f, 0, "US"),
        CharacterVoiceProfile("Gontrok", VoiceGender.MALE, 0.68f, 0.93f, 2, "AU", SituationMood.ANGRY),
        CharacterVoiceProfile("Fyron", VoiceGender.MALE, 0.88f, 1.02f, 4, "US"),
        CharacterVoiceProfile("Billy Bob", VoiceGender.MALE, 1.08f, 1.07f, 0, "AU"),
        CharacterVoiceProfile("Golden Fox", VoiceGender.FEMALE, 0.91f, 0.90f, 4, "GB", SituationMood.EERIE),
        CharacterVoiceProfile("Bruce", VoiceGender.MALE, 0.84f, 0.97f, 1, "US"),
        CharacterVoiceProfile("Wilhelm", VoiceGender.MALE, 0.87f, 0.95f, 3, "GB"),
        CharacterVoiceProfile("Nolderan", VoiceGender.MALE, 0.81f, 0.90f, 1, "GB"),
        CharacterVoiceProfile("Albert", VoiceGender.MALE, 0.94f, 1.01f, 0, "US"),
        CharacterVoiceProfile("Henry", VoiceGender.MALE, 0.88f, 0.96f, 1, "US"),
        CharacterVoiceProfile("Zack", VoiceGender.MALE, 1.05f, 1.04f, 0, "US"),
    ).associateBy { it.name }

    // Ordered longest-first for reliable speaker matching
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

    // Well-known Android Google TTS English voice gender tags (heuristic fallback when API lacks gender metadata)
    private val knownMaleTokens = listOf("tpd", "iol", "iom", "gbb", "gbd", "rjs", "afb", "afd", "inb", "ind", "male", "_m_", "-m-")
    private val knownFemaleTokens = listOf("tpf", "tpc", "sfg", "iob", "gba", "gbc", "gbg", "afa", "afc", "ina", "inc", "female", "_f_", "-f-")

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
                    discoverEnglishVoices(engine)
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
                            val parts = utteranceId?.split(":") ?: return
                            val gen = parts.getOrNull(0)?.toLongOrNull() ?: return
                            val segIdx = parts.getOrNull(2)?.toIntOrNull() ?: return
                            if (gen == activeGeneration) {
                                advanceTo(segIdx + 1, gen)
                            }
                        }
                    })
                    _playback.value = _playback.value.copy(
                        isReady = true,
                        availableEnglishVoices = allEnVoices.size,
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

    private fun discoverEnglishVoices(engine: TextToSpeech) {
        val raw = runCatching { engine.voices.orEmpty() }.getOrDefault(emptySet())
        val english = raw
            .filter { it.locale?.language.equals("en", ignoreCase = true) }
            .sortedWith(
                compareBy<Voice> { it.isNetworkConnectionRequired } // Prefer instant offline voices
                    .thenByDescending { it.quality }
                    .thenBy { it.name },
            )
        allEnVoices = english
        val males = ArrayList<Voice>()
        val females = ArrayList<Voice>()
        for (v in english) {
            val lower = v.name.lowercase(Locale.US)
            when {
                knownMaleTokens.any { lower.contains(it) } -> males.add(v)
                knownFemaleTokens.any { lower.contains(it) } -> females.add(v)
            }
        }
        // Fallback: split remaining English voices evenly if vendor uses custom voice names
        if (males.isEmpty() && english.isNotEmpty()) {
            males.addAll(english.filterIndexed { idx, _ -> idx % 2 == 0 })
        }
        if (females.isEmpty() && english.isNotEmpty()) {
            females.addAll(english.filterIndexed { idx, _ -> idx % 2 == 1 }.ifEmpty { english })
        }
        maleVoices = males
        femaleVoices = females
    }

    private fun pickVoiceFor(profile: CharacterVoiceProfile): Voice? {
        val pool = when (profile.gender) {
            VoiceGender.MALE -> maleVoices.ifEmpty { allEnVoices }
            VoiceGender.FEMALE -> femaleVoices.ifEmpty { allEnVoices }
            VoiceGender.NEUTRAL -> allEnVoices
        }
        if (pool.isEmpty()) return null
        val regional = pool.filter { it.locale?.country.equals(profile.preferredRegion, ignoreCase = true) }
        val chosenPool = if (regional.isNotEmpty()) regional else pool
        return chosenPool[profile.voiceSlot % chosenPool.size]
    }

    fun togglePlayPause(sceneId: String, paragraphs: List<String>) {
        val st = _playback.value
        if (st.isPlaying && currentSceneId == sceneId) {
            pause()
        } else if (st.isPaused && currentSceneId == sceneId && currentSegments.isNotEmpty()) {
            resume()
        } else {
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
        val sample = listOf(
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
        val profile = characterCast[seg.speaker] ?: characterCast["Narrator"]!!

        val effectivePitch: Float
        val effectiveRate: Float
        val volume: Float

        if (prefs.expressiveVoices) {
            pickVoiceFor(profile)?.let { v ->
                runCatching { engine.voice = v }
            }
            effectivePitch = (profile.basePitch * seg.mood.pitchMul).coerceIn(0.55f, 1.60f)
            effectiveRate = (profile.baseRate * seg.mood.rateMul * prefs.speechRate).coerceIn(0.60f, 1.75f)
            volume = seg.mood.volume
        } else {
            allEnVoices.firstOrNull()?.let { v -> runCatching { engine.voice = v } }
            effectivePitch = 1.0f
            effectiveRate = prefs.speechRate.coerceIn(0.75f, 1.50f)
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

    /**
     * Splits English Magium prose paragraphs into ordered Narration & Character Dialogue segments,
     * resolving speakers and situational moods automatically.
     */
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
                // Pure narration paragraph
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
        // 1. Attribution directly after quote: e.g. "Rose said", "asked Daren", "I reply"
        detectAttributionInClause(afterText.take(90))?.let { return it }
        // 2. Attribution directly before quote: e.g. "Daren sighed and said," / "I ask,"
        detectAttributionInClause(beforeText.takeLast(90))?.let { return it }
        // 3. Any character named in the trailing narration clause
        findMentionedCharacter(afterText.take(70))?.let { return it }
        // 4. Any character named right before the quote
        findMentionedCharacter(beforeText.takeLast(70))?.let { return it }
        // 5. First-person Barry narration immediately preceding/following
        val firstPersonRegex = Regex("\\b(I|me|my)\\b")
        if (firstPersonRegex.containsMatchIn(afterText.take(35)) || firstPersonRegex.containsMatchIn(beforeText.takeLast(35))) {
            return "Barry"
        }
        // 6. If the quote directly addresses a character by name (e.g. "Hey Daren!"), speaker is usually someone else (Barry or recent)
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

        // Check first-person "I say / I ask / I reply / I shout" -> Barry
        if (Regex("\\bi\\s+(?:${speechVerbs.joinToString("|")})\\b").containsMatchIn(lower)) {
            return "Barry"
        }
        // Check each character name near the speech verb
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

        // Whispering / quiet delivery
        if (Regex("\\b(whisper|whispered|whispering|murmur|murmured|mutter|muttered|hissed|quietly|softly|under (?:his|her|my) breath|low voice)\\b").containsMatchIn(lower)) {
            return SituationMood.WHISPERING
        }
        // Shouting / urgent exclamation
        if (Regex("\\b(shout|shouted|shouting|yell|yelled|scream|screamed|roar|roared|bellow|bellowed|cried out|watch out|look out|run!)\\b").containsMatchIn(lower) ||
            spokenOnly.contains("!!") ||
            (spokenOnly.endsWith("!") && Regex("\\b[A-Z]{3,}\\b").containsMatchIn(spokenOnly))
        ) {
            return SituationMood.SHOUTING
        }
        // Angry / menacing
        if (Regex("\\b(growl|growled|snarl|snarled|snapped|furiously|angrily|glared|threaten|threatened|warned|coldly|bastard|shut up|how dare|kill you)\\b").containsMatchIn(lower)) {
            return SituationMood.ANGRY
        }
        // Playful / laughing / teasing
        if (Regex("\\b(laugh|laughed|laughing|giggle|giggled|chuckle|chuckled|cackle|cackled|snicker|grin|grinned|smirk|smirked|teased|joked|haha|hahaha|hehe|playfully|amused)\\b").containsMatchIn(lower)) {
            return SituationMood.PLAYFUL
        }
        // Combat / high tension
        if (Regex("\\b(sword|blade|fireball|spell|attack|dodge|dodged|strike|struck|blood|blast|lightning|combat|fight|fighting|enemy|ambush|explosion|dagger|arrow)\\b").containsMatchIn(lower)) {
            return SituationMood.COMBAT
        }
        // Sad / somber / grief
        if (Regex("\\b(sigh|sighed|tears|crying|wept|sorry|sadly|mourn|grief|dead|died|death|regret|alone|heavily|apologize|forgive)\\b").containsMatchIn(lower) ||
            spokenOnly.contains("...")
        ) {
            return SituationMood.SOMBER
        }
        // Eerie / arcane / mysterious
        if (Regex("\\b(eerie|chilling|ominous|shadow|darkness|ethereal|prophecy|ancient|timeweaver|banshee|stillwater|lessathi|magium)\\b").containsMatchIn(lower)) {
            return SituationMood.EERIE
        }
        // Exclamation (general urgency/excitement)
        if (spokenOnly.endsWith("!")) {
            return SituationMood.SHOUTING
        }
        // Questioning inflection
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
