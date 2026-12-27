package com.magium.rust

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString

enum class MagiumTab {
    STORY, STATS, SAVES, ACHIEVEMENTS, MENU, SETTINGS, ABOUT
}

data class MagiumUiState(
    val loading: Boolean = true,
    val snapshot: FullUiSnapshotDto? = null,
    val translatedScene: SceneViewDto? = null,
    val translatedBooks: Map<Int, BookAchievementsDto> = emptyMap(),
    val isTranslating: Boolean = false,
    val currentTab: MagiumTab = MagiumTab.STORY,
    val toastQueue: List<AchievementToastDto> = emptyList(),
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val sceneScrollToken: Long = 0L,
    // In-App GitHub Updater state
    val updateInfo: UpdateInfo? = null,
    val isCheckingUpdate: Boolean = false,
    val updateDownloadProgress: Float? = null,
    val updateDismissed: Boolean = false,
)

class MagiumViewModel(application: Application) : AndroidViewModel(application) {
    private val _state = MutableStateFlow(MagiumUiState())
    val state: StateFlow<MagiumUiState> = _state.asStateFlow()

    private val translator = MagiumTranslator(application.filesDir)
    private val voiceEngine = MagiumVoiceEngine(application)
    val voicePlayback: StateFlow<VoicePlaybackState> = voiceEngine.playback
    private var sceneTranslateJob: Job? = null
    private var prefetchJob: Job? = null
    private var bookTranslateJob: Job? = null

    val appVersionName: String = runCatching {
        application.packageManager.getPackageInfo(application.packageName, 0).versionName ?: "2.0.0"
    }.getOrDefault("2.0.0")

    init {
        val dir = application.filesDir.absolutePath
        runBridge { MagiumBridge.nativeInit(dir) }
        // BATTERY OPTIMIZATION: Check GitHub Releases silently at most once every 12 hours
        // instead of waking the modem on every app launch!
        val sp = application.getSharedPreferences("magium_updater_prefs", Context.MODE_PRIVATE)
        val lastCheck = sp.getLong("last_silent_check_ms", 0L)
        if (System.currentTimeMillis() - lastCheck > 12L * 60L * 60L * 1000L) {
            sp.edit().putLong("last_silent_check_ms", System.currentTimeMillis()).apply()
            checkForUpdates(silent = true)
        }
    }

    private fun maybeTranslateCurrentScene(snap: FullUiSnapshotDto) {
        val locale = snap.settings.locale
        if (!snap.settings.autoTranslateStory || !translator.needsTranslation(locale)) {
            sceneTranslateJob?.cancel()
            prefetchJob?.cancel()
            _state.value = _state.value.copy(
                translatedScene = null,
                translatedBooks = emptyMap(),
                isTranslating = false,
            )
            return
        }

        sceneTranslateJob?.cancel()
        prefetchJob?.cancel()
        val sceneToTranslate = snap.scene
        sceneTranslateJob = viewModelScope.launch {
            _state.value = _state.value.copy(isTranslating = true)
            val translated = translator.translateScene(sceneToTranslate, locale)
            val latest = _state.value
            if (latest.snapshot?.scene?.id == sceneToTranslate.id && latest.snapshot.settings.locale == locale) {
                _state.value = latest.copy(
                    translatedScene = translated,
                    isTranslating = false,
                )
                // Predictive prefetch of reachable next scenes so next tap loads in 0ms!
                // Skipped automatically in Battery Saver Mode to minimize radio wakeups.
                if (!latest.snapshot.settings.batterySaverMode) {
                    launchNextScenesPrefetch(sceneToTranslate, locale)
                }
            }
        }
    }

    private fun launchNextScenesPrefetch(scene: SceneViewDto, locale: String) {
        // BATTERY OPTIMIZATION: Only prefetch the primary next scene after a 1.4s reading delay
        // so rapid tapping/skipping never triggers wasted HTTP radio bursts!
        val targetId = scene.choices
            .map { it.target }
            .firstOrNull { it.isNotBlank() && it != scene.id }
            ?: return

        prefetchJob = viewModelScope.launch(Dispatchers.IO) {
            delay(1400L)
            val nextTexts = LinkedHashSet<String>()
            runCatching {
                val raw = MagiumBridge.nativeGetScenePrefetchTexts(targetId)
                val env = MagiumBridge.json.decodeFromString<JniEnvelope<List<String>>>(raw)
                env.data?.forEach { if (it.isNotBlank()) nextTexts.add(it) }
            }
            if (nextTexts.isNotEmpty()) {
                translator.prefetchTexts(nextTexts.toList(), locale)
            }
        }
    }

    fun ensureBookAchievementsTranslated(bookNum: Int) {
        val snap = _state.value.snapshot ?: return
        val locale = snap.settings.locale
        if (!snap.settings.autoTranslateStory || !translator.needsTranslation(locale)) return
        if (_state.value.translatedBooks.containsKey(bookNum)) return
        val book = snap.achievementsBooks.firstOrNull { it.bookNum == bookNum } ?: return

        bookTranslateJob?.cancel()
        bookTranslateJob = viewModelScope.launch {
            val translated = translator.translateBookAchievements(book, locale)
            val latest = _state.value
            if (latest.snapshot?.settings?.locale == locale) {
                _state.value = latest.copy(
                    translatedBooks = latest.translatedBooks + (bookNum to translated),
                )
            }
        }
    }

    fun checkForUpdates(silent: Boolean = false) {
        if (_state.value.isCheckingUpdate) return
        viewModelScope.launch {
            _state.value = _state.value.copy(isCheckingUpdate = true)
            val res = MagiumUpdater.checkLatestRelease(appVersionName)
            res.onSuccess { info ->
                _state.value = _state.value.copy(
                    isCheckingUpdate = false,
                    updateInfo = info,
                    updateDismissed = if (!silent) false else _state.value.updateDismissed,
                    statusMessage = if (!silent) {
                        if (info.isNewer) "Update available: v${info.latestVersion}" else "You're on the latest version (v$appVersionName)"
                    } else null,
                )
            }.onFailure { err ->
                _state.value = _state.value.copy(
                    isCheckingUpdate = false,
                    errorMessage = if (!silent) "Update check failed: ${err.message}" else null,
                )
            }
        }
    }

    fun downloadAndInstallUpdate(context: Context) {
        val info = _state.value.updateInfo ?: return
        if (_state.value.updateDownloadProgress != null) return
        viewModelScope.launch {
            _state.value = _state.value.copy(updateDownloadProgress = 0.02f)
            val res = MagiumUpdater.downloadAndInstallApk(context, info.apkUrl) { pct ->
                _state.value = _state.value.copy(updateDownloadProgress = pct)
            }
            res.onSuccess {
                _state.value = _state.value.copy(
                    updateDownloadProgress = null,
                    statusMessage = "Update downloaded — follow Android prompt to install",
                )
            }.onFailure { err ->
                _state.value = _state.value.copy(
                    updateDownloadProgress = null,
                    errorMessage = "Download failed: ${err.message}",
                )
            }
        }
    }

    fun dismissUpdateBanner() {
        _state.value = _state.value.copy(updateDismissed = true)
    }

    private fun runBridge(
        incrementScroll: Boolean = false,
        onStatus: String? = null,
        call: () -> String,
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val raw = call()
                val env = MagiumBridge.json.decodeFromString<JniEnvelope<FullUiSnapshotDto>>(raw)
                if (env.ok && env.data != null) {
                    val snap = env.data
                    val newToasts = snap.scene.unlockedAchievements + snap.stats.unlockedAchievements
                    val cur = _state.value
                    val localeChanged = cur.snapshot?.settings?.locale != snap.settings.locale
                    val sceneChanged = cur.snapshot?.scene?.id != snap.scene.id ||
                        cur.snapshot?.scene?.paragraphs != snap.scene.paragraphs
                    val nextTab = when (env.navigateTo) {
                        "story" -> MagiumTab.STORY
                        "stats" -> MagiumTab.STATS
                        "saves" -> MagiumTab.SAVES
                        else -> cur.currentTab
                    }
                    _state.value = cur.copy(
                        loading = false,
                        snapshot = snap,
                        translatedScene = if (localeChanged || sceneChanged) null else cur.translatedScene,
                        translatedBooks = if (localeChanged) emptyMap() else cur.translatedBooks,
                        currentTab = nextTab,
                        toastQueue = cur.toastQueue + newToasts,
                        statusMessage = onStatus,
                        errorMessage = null,
                        sceneScrollToken = if (incrementScroll || env.navigateTo == "story") {
                            cur.sceneScrollToken + 1
                        } else {
                            cur.sceneScrollToken
                        },
                    )
                    if (localeChanged || sceneChanged || !snap.settings.autoTranslateStory) {
                        maybeTranslateCurrentScene(snap)
                    }
                } else {
                    _state.value = _state.value.copy(
                        loading = false,
                        errorMessage = env.error ?: "Unknown engine error",
                    )
                }
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    loading = false,
                    errorMessage = e.message ?: "Engine bridge error",
                )
            }
        }
    }

    fun navigate(tab: MagiumTab) {
        if (tab == MagiumTab.STATS) {
            _state.value = _state.value.copy(currentTab = tab)
            runBridge { MagiumBridge.nativeGetSnapshot(1) }
        } else {
            _state.value = _state.value.copy(currentTab = tab)
        }
    }

    fun choose(index: Int) {
        runBridge(incrementScroll = true) { MagiumBridge.nativeChoose(index) }
    }

    fun applyStats(deltas: Map<String, Long>) {
        val payload = MagiumBridge.json.encodeToString(deltas)
        runBridge(onStatus = "Stats updated") { MagiumBridge.nativeApplyStats(payload) }
    }

    fun markStatsIntroSeen() {
        runBridge { MagiumBridge.nativeMarkStatsIntroSeen() }
    }

    fun newGame() {
        runBridge(incrementScroll = true, onStatus = "Started a new journey") {
            MagiumBridge.nativeNewGame()
        }
    }

    fun loadCheckpoint() {
        runBridge(incrementScroll = true, onStatus = "Loaded last checkpoint") {
            MagiumBridge.nativeLoadCheckpoint()
        }
    }

    fun quickSave() {
        runBridge(onStatus = "Quick Save updated") {
            MagiumBridge.nativeQuickSave()
        }
    }

    fun quickLoad() {
        runBridge(incrementScroll = true, onStatus = "Loaded Quick Save") {
            MagiumBridge.nativeQuickLoad()
        }
    }

    fun saveSlot(slot: Int) {
        runBridge(onStatus = "Saved to Slot $slot") { MagiumBridge.nativeSaveSlot(slot) }
    }

    fun loadSlot(slot: Int) {
        runBridge(incrementScroll = true, onStatus = "Loaded Slot $slot") {
            MagiumBridge.nativeLoadSlot(slot)
        }
    }

    fun renameSlot(slot: Int, newName: String) {
        runBridge(onStatus = "Renamed Slot $slot") { MagiumBridge.nativeRenameSlot(slot, newName) }
    }

    fun deleteSlot(slot: Int) {
        runBridge(onStatus = "Cleared Slot $slot") { MagiumBridge.nativeDeleteSlot(slot) }
    }

    fun exportString(action: () -> String, onReady: (String) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val env = MagiumBridge.json.decodeFromString<JniEnvelope<String>>(action())
                if (env.ok && env.data != null) {
                    onReady(env.data)
                    _state.value = _state.value.copy(statusMessage = "Copied save string to clipboard")
                } else {
                    _state.value = _state.value.copy(errorMessage = env.error ?: "Export failed")
                }
            } catch (e: Exception) {
                _state.value = _state.value.copy(errorMessage = e.message ?: "Export failed")
            }
        }
    }

    fun importSlot(slot: Int, encoded: String) {
        runBridge(onStatus = "Imported save into Slot $slot") {
            MagiumBridge.nativeImportSlot(slot, encoded)
        }
    }

    fun importAchievements(encoded: String) {
        runBridge(onStatus = "Achievements imported") {
            MagiumBridge.nativeImportAchievements(encoded)
        }
    }

    fun importAll(encoded: String) {
        runBridge(incrementScroll = true, onStatus = "All saves and achievements restored") {
            MagiumBridge.nativeImportAll(encoded)
        }
    }

    fun updateSettings(settings: UserSettingsDto) {
        val prevAuto = _state.value.snapshot?.settings?.autoTranslateStory
        val payload = MagiumBridge.json.encodeToString(settings)
        runBridge { MagiumBridge.nativeUpdateSettings(payload) }
        if (prevAuto != settings.autoTranslateStory) {
            _state.value.snapshot?.let { snap ->
                maybeTranslateCurrentScene(snap.copy(settings = settings))
            }
        }
    }

    fun activateCheatMode() {
        runBridge(onStatus = "Cheat mode activated: 50 available stat points") {
            MagiumBridge.nativeActivateCheatMode()
        }
    }

    fun undoChoice() {
        runBridge(incrementScroll = true, onStatus = "Rewound to previous scene") {
            MagiumBridge.nativeUndoChoice()
        }
    }

    fun importSmart(slot: Int, raw: String) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val resp = MagiumBridge.nativeImportSmart(slot, raw)
                val env = MagiumBridge.json.decodeFromString<JniEnvelope<FullUiSnapshotDto>>(resp)
                if (env.ok && env.data != null) {
                    val cur = _state.value
                    _state.value = cur.copy(
                        loading = false,
                        snapshot = env.data,
                        statusMessage = env.navigateTo ?: "Save imported successfully",
                        errorMessage = null,
                        sceneScrollToken = cur.sceneScrollToken + 1,
                    )
                } else {
                    _state.value = _state.value.copy(
                        errorMessage = env.error ?: "Import failed",
                    )
                }
            } catch (e: Exception) {
                _state.value = _state.value.copy(errorMessage = e.message ?: "Import failed")
            }
        }
    }

    fun jumpToBook(book: Int, roseSaved: Boolean) {
        runBridge(incrementScroll = true, onStatus = "Started Book $book") {
            MagiumBridge.nativeJumpToBook(book, if (roseSaved) 1 else 0)
        }
    }

    fun popAchievementToast() {
        val cur = _state.value
        if (cur.toastQueue.isNotEmpty()) {
            _state.value = cur.copy(toastQueue = cur.toastQueue.drop(1))
        }
    }

    fun toggleVoiceNarration() {
        val cur = _state.value
        val snap = cur.snapshot ?: return
        val locale = snap.settings.locale
        if (locale != "en" && locale != "ar") return
        val scene = if (locale == "ar") (cur.translatedScene ?: snap.scene) else snap.scene
        voiceEngine.togglePlayPause(
            sceneId = scene.id,
            paragraphs = scene.paragraphs,
            choices = scene.choices.map { it.text },
            lang = locale,
        )
    }

    fun startVoiceNarrationForCurrentScene() {
        val cur = _state.value
        val snap = cur.snapshot ?: return
        val locale = snap.settings.locale
        if (locale != "en" && locale != "ar") return
        val scene = if (locale == "ar") (cur.translatedScene ?: snap.scene) else snap.scene
        voiceEngine.speakScene(
            sceneId = scene.id,
            paragraphs = scene.paragraphs,
            choices = scene.choices.map { it.text },
            lang = locale,
            startParagraph = 0,
        )
    }

    fun voicePrevParagraph() = voiceEngine.skipPrevParagraph()
    fun voiceNextParagraph() = voiceEngine.skipNextParagraph()
    fun voiceStop() = voiceEngine.stop()
    fun previewCharacterVoices() {
        val locale = _state.value.snapshot?.settings?.locale ?: "en"
        voiceEngine.previewCharacterSample(if (locale == "ar") "ar" else "en")
    }
    fun previewArabicVoice(voiceId: String) = voiceEngine.previewSpecificArabicVoice(voiceId)
    fun refreshNarratorVoice() = voiceEngine.refreshVoicePrefs()
    fun ensureVoiceCatalogLoaded() = voiceEngine.ensureInitialized()

    /** Called on Activity ON_STOP: flushes dirty translation cache & unbinds idle TTS daemon! */
    fun onAppBackgrounded() {
        prefetchJob?.cancel()
        viewModelScope.launch(Dispatchers.IO) {
            translator.flushCaches()
        }
        voiceEngine.releaseIfIdle()
    }

    fun clearStatus() {
        _state.value = _state.value.copy(statusMessage = null, errorMessage = null)
    }

    override fun onCleared() {
        super.onCleared()
        translator.flushCaches()
        voiceEngine.shutdown()
    }
}
