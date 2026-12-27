package com.magium.rust

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

object MagiumBridge {
    init {
        System.loadLibrary("magium_android")
    }

    val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
    }

    external fun nativeInit(storageDir: String): String
    external fun nativeGetSnapshot(triggeredStatsOpen: Int): String
    external fun nativeChoose(choiceIndex: Int): String
    external fun nativeApplyStats(deltasJson: String): String
    external fun nativeMarkStatsIntroSeen(): String
    external fun nativeNewGame(): String
    external fun nativeLoadCheckpoint(): String
    external fun nativeQuickSave(): String
    external fun nativeQuickLoad(): String
    external fun nativeSaveSlot(slot: Int): String
    external fun nativeLoadSlot(slot: Int): String
    external fun nativeRenameSlot(slot: Int, name: String): String
    external fun nativeDeleteSlot(slot: Int): String
    external fun nativeExportSlot(slot: Int): String
    external fun nativeImportSlot(slot: Int, encoded: String): String
    external fun nativeExportAchievements(): String
    external fun nativeImportAchievements(encoded: String): String
    external fun nativeExportAll(): String
    external fun nativeImportAll(encoded: String): String
    external fun nativeUpdateSettings(settingsJson: String): String
    external fun nativeActivateCheatMode(): String
    external fun nativeUndoChoice(): String
    external fun nativeImportSmart(slot: Int, raw: String): String
    external fun nativeJumpToBook(book: Int, roseSaved: Int): String
    external fun nativeGetScenePrefetchTexts(sceneId: String): String
}

@Serializable
data class JniEnvelope<T>(
    val ok: Boolean,
    val data: T? = null,
    val error: String? = null,
    @SerialName("navigate_to") val navigateTo: String? = null,
)

@Serializable
data class StatCheckBannerDto(
    val text: String,
    val success: Boolean,
    @SerialName("device_locked") val deviceLocked: Boolean = false,
)

@Serializable
data class ChoiceViewDto(
    val index: Int,
    val text: String,
    val target: String,
    val special: String? = null,
)

@Serializable
data class AchievementToastDto(
    val title: String,
    val caption: String,
    val variable: String,
)

@Serializable
data class SceneViewDto(
    val id: String,
    val book: Int,
    val chapter: Int,
    val header: String,
    @SerialName("checkpoint_reached") val checkpointReached: Boolean,
    @SerialName("checkpoint_banner") val checkpointBanner: String,
    @SerialName("stat_checks") val statChecks: List<StatCheckBannerDto>,
    val paragraphs: List<String>,
    val choices: List<ChoiceViewDto>,
    @SerialName("unlocked_achievements") val unlockedAchievements: List<AchievementToastDto>,
    @SerialName("available_points") val availablePoints: Long,
    @SerialName("has_checkpoint") val hasCheckpoint: Boolean,
    @SerialName("has_quick_save") val hasQuickSave: Boolean = false,
    @SerialName("can_undo") val canUndo: Boolean = false,
)

@Serializable
data class StatEntryDto(
    val key: String,
    val label: String,
    val value: Long,
    @SerialName("max_value") val maxValue: Long,
    val category: String,
    val spendable: Boolean,
)

@Serializable
data class StatsViewDto(
    @SerialName("available_points") val availablePoints: Long,
    @SerialName("max_stat") val maxStat: Long,
    val stats: List<StatEntryDto>,
    @SerialName("show_aura_stats") val showAuraStats: Boolean,
    @SerialName("show_magic_stats") val showMagicStats: Boolean,
    @SerialName("maximized_easter_egg") val maximizedEasterEgg: Boolean,
    @SerialName("stats_intro_seen") val statsIntroSeen: Boolean,
    @SerialName("intro_text") val introText: String,
    @SerialName("example_fail") val exampleFail: String,
    @SerialName("example_success") val exampleSuccess: String,
    @SerialName("unlocked_achievements") val unlockedAchievements: List<AchievementToastDto>,
)

@Serializable
data class SaveSlotSummaryDto(
    val index: Int,
    val key: String,
    val occupied: Boolean,
    val name: String,
    val date: String,
    @SerialName("scene_header") val sceneHeader: String,
)

@Serializable
data class AchievementItemDto(
    val title: String,
    val caption: String,
    val variable: String,
    val unlocked: Boolean,
)

@Serializable
data class ChapterAchievementsDto(
    @SerialName("chapter_num") val chapterNum: Int,
    @SerialName("chapter_label") val chapterLabel: String,
    @SerialName("unlocked_count") val unlockedCount: Int,
    @SerialName("total_count") val totalCount: Int,
    val items: List<AchievementItemDto>,
)

@Serializable
data class BookAchievementsDto(
    @SerialName("book_num") val bookNum: Int,
    @SerialName("book_label") val bookLabel: String,
    @SerialName("unlocked_count") val unlockedCount: Int,
    @SerialName("total_count") val totalCount: Int,
    val chapters: List<ChapterAchievementsDto>,
)

@Serializable
data class LocaleOptionDto(
    val code: String,
    val name: String,
)

@Serializable
data class HistoryEntryDto(
    @SerialName("scene_id") val sceneId: String,
    val header: String,
    @SerialName("choice_text") val choiceText: String,
    val excerpt: String,
)

@Serializable
data class UserSettingsDto(
    val locale: String = "en",
    val theme: String = "obsidian-grimoire",
    @SerialName("font_scale") val fontScale: Float = 1.0f,
    @SerialName("line_height_scale") val lineHeightScale: Float = 1.0f,
    @SerialName("stats_intro_seen") val statsIntroSeen: Boolean = false,
    @SerialName("font_family") val fontFamily: String = "serif",
    @SerialName("reading_width") val readingWidth: String = "balanced",
    @SerialName("justify_text") val justifyText: Boolean = false,
    @SerialName("drop_cap") val dropCap: Boolean = true,
    @SerialName("haptics_enabled") val hapticsEnabled: Boolean = true,
    @SerialName("keep_screen_on") val keepScreenOn: Boolean = false,
    @SerialName("auto_translate_story") val autoTranslateStory: Boolean = true,
    @SerialName("eye_filter_enabled") val eyeFilterEnabled: Boolean = false,
    @SerialName("eye_filter_strength") val eyeFilterStrength: Float = 0.25f,
    @SerialName("eye_filter_preset") val eyeFilterPreset: String = "amber",
    @SerialName("magnifier_enabled") val magnifierEnabled: Boolean = true,
    @SerialName("magnifier_zoom") val magnifierZoom: Float = 1.8f,
    @SerialName("magnifier_size") val magnifierSize: String = "medium",
    @SerialName("magnifier_delay_ms") val magnifierDelayMs: Int = 450,
    @SerialName("battery_saver_mode") val batterySaverMode: Boolean = false,
    @SerialName("paragraph_spacing") val paragraphSpacing: Float = 1.0f,
    @SerialName("choice_style") val choiceStyle: String = "pillar",
)

@Serializable
data class FullUiSnapshotDto(
    val scene: SceneViewDto,
    val stats: StatsViewDto,
    val saves: List<SaveSlotSummaryDto>,
    @SerialName("achievements_books") val achievementsBooks: List<BookAchievementsDto>,
    @SerialName("total_achievements_unlocked") val totalAchievementsUnlocked: Int,
    @SerialName("total_achievements_count") val totalAchievementsCount: Int,
    val settings: UserSettingsDto,
    val locales: List<LocaleOptionDto>,
    val ui: Map<String, String>,
    val history: List<HistoryEntryDto> = emptyList(),
)
